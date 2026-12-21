package com.arch.nancheng.service.impl;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.Closeable;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * 陶片重量统计表 Word（.docx）生成器
 *
 * <p>实现思路：<b>以随工程分发的模板 {@code templates/pottery-weight-template.docx} 为底稿</b>，
 * 只改写 {@code word/document.xml}，其余部件（styles.xml、页脚、主题、文档属性等）原样保留。
 * 这样导出文档与模板样式完全一致：表格边框、斜线角标、字号字色、列宽、页边距都不需要在
 * 代码里重复描述，也不会随模板调整而走样。</p>
 *
 * <p>不引入任何第三方依赖：解包/打包用 JDK 自带 {@code java.util.zip}，
 * 改写 XML 用 JDK 自带 {@code javax.xml} DOM。</p>
 *
 * <p>★ XML 解析刻意采用<b>非命名空间感知</b>模式（{@code setNamespaceAware(false)}）：
 * OOXML 大量使用 {@code mc:Ignorable="w14 wp14"} 这类「属性值里引用前缀」的做法，
 * 命名空间感知模式下重新序列化会丢弃未被元素使用的前缀声明，导致 Word 报「内容有问题」。
 * 非感知模式下前缀与 xmlns 声明都按普通文本/属性保留，改写最安全。</p>
 */
public final class PotteryWeightDocxBuilder {

    /** 模板在 classpath 中的位置 */
    private static final String TEMPLATE_RESOURCE = "/templates/pottery-weight-template.docx";

    /** 模板中正文主文档部件名 */
    private static final String DOCUMENT_XML = "word/document.xml";

    /** 数据行（纹饰行）的单元格个数：竖排纹饰窄列 + 纹饰名 + 14 个陶色 + 行合计 + 行百分比 */
    private static final int DATA_ROW_CELL_COUNT = 18;

    /** 数据行内列下标 */
    private static final int CELL_PATTERN_NAME = 1;
    private static final int CELL_FIRST_VALUE = 2;
    private static final int CELL_ROW_TOTAL = 16;
    private static final int CELL_ROW_PCT = 17;

    /** 汇总区四行顺序：小计 / 百分比 / 合计 / 陶质分组百分比 */
    private static final int SUMMARY_SUBTOTAL = 0;
    private static final int SUMMARY_COLUMN_PCT = 1;
    private static final int SUMMARY_GROUP_TOTAL = 2;
    private static final int SUMMARY_GROUP_PCT = 3;

    private PotteryWeightDocxBuilder() {
    }

    /**
     * 段落改写规则：命中段首关键字后，对该段全文做字符串替换并整段重写。
     * <p>模板中的信息行被拆成多个 run（如「发掘年度：2024」「探方号：T6360-1」分属不同 run），
     * 逐 run 替换容易漏字，故先取整段纯文本再替换，最后合并为单个 run 写回。</p>
     */
    public static final class ParagraphRewrite {
        /** 段首关键字（命中则改写该段） */
        public final String startsWith;
        /** 段内文本替换表：键为待替换原文，值为新文本 */
        public final Map<String, String> replacements = new LinkedHashMap<String, String>();
        /** 段内正则替换表：键为正则（捕获组用 $1），值为新文本 */
        public final Map<String, String> regexReplacements = new LinkedHashMap<String, String>();

        public ParagraphRewrite(String startsWith) {
            this.startsWith = startsWith;
        }

        public ParagraphRewrite replace(String from, String to) {
            replacements.put(from, to);
            return this;
        }

        /**
         * 正则替换（用于「发掘年度：2024」这类值长度不定的场合）
         *
         * @param regex       正则表达式
         * @param replacement 替换文本（$1 等捕获组会被替换为实际值）
         */
        public ParagraphRewrite replaceRegex(String regex, String replacement) {
            regexReplacements.put(regex, replacement);
            return this;
        }
    }

    /**
     * 一行纹饰的填充内容
     */
    public static final class PatternFill {
        /** 纹饰名称 */
        public final String patternName;
        /** 14 个陶色格的值（下标 0..13：夹砂红灰褐黑黑皮白灰皮、泥质红灰褐黑黑皮白灰皮） */
        public final String[] colorValues = new String[14];
        /** 行合计 */
        public String rowTotal = "";
        /** 行百分比 */
        public String rowPct = "";

        public PatternFill(String patternName) {
            this.patternName = patternName;
        }
    }

    /**
     * 文档改写内容
     */
    public static final class DocPatch {
        /** 段落改写规则 */
        public final List<ParagraphRewrite> paragraphRewrites = new ArrayList<ParagraphRewrite>();
        /** 纹饰行填充内容（按期望顺序） */
        public final List<PatternFill> patternFills = new ArrayList<PatternFill>();
        /** 汇总区：各陶色列小计（14 个） */
        public final String[] columnSubtotals = new String[14];
        /** 汇总区：各陶色列百分比（14 个） */
        public final String[] columnPcts = new String[14];
        /** 汇总区：夹砂组小计 */
        public String groupTotal1 = "";
        /** 汇总区：泥质组小计 */
        public String groupTotal2 = "";
        /** 汇总区：夹砂组百分比 */
        public String groupPct1 = "";
        /** 汇总区：泥质组百分比 */
        public String groupPct2 = "";
        /** 汇总区：总计 */
        public String grandTotal = "";
        /** 汇总区：总百分比 */
        public String grandPct = "";
    }

    /**
     * 生成 Word 文档字节流
     *
     * @param patch 改写内容
     * @return .docx 文件字节
     */
    public static byte[] build(DocPatch patch) {
        Map<String, byte[]> parts = readTemplate();
        byte[] xml = parts.get(DOCUMENT_XML);
        if (xml == null) {
            throw new IllegalStateException("模板缺少正文部件：" + DOCUMENT_XML);
        }
        parts.put(DOCUMENT_XML, patchDocumentXml(xml, patch));
        return writeZip(parts);
    }

    /** 读取模板 docx 的全部部件（保持原有顺序，zip 首个部件须为 [Content_Types].xml） */
    private static Map<String, byte[]> readTemplate() {
        InputStream in = PotteryWeightDocxBuilder.class.getResourceAsStream(TEMPLATE_RESOURCE);
        if (in == null) {
            throw new IllegalStateException("未找到陶片重量统计表 Word 模板：" + TEMPLATE_RESOURCE);
        }
        Map<String, byte[]> parts = new LinkedHashMap<String, byte[]>();
        try {
            ZipInputStream zis = new ZipInputStream(in);
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                if (entry.isDirectory()) {
                    continue;
                }
                parts.put(entry.getName(), readAll(zis));
            }
            zis.close();
        } catch (Exception e) {
            throw new IllegalStateException("读取陶片重量统计表 Word 模板失败：" + e.getMessage(), e);
        } finally {
            closeQuietly(in);
        }
        return parts;
    }

    /** 改写正文 XML */
    private static byte[] patchDocumentXml(byte[] xml, DocPatch patch) {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            // 非命名空间感知：见类注释中关于 mc:Ignorable 的说明
            factory.setNamespaceAware(false);
            factory.setExpandEntityReferences(false);
            DocumentBuilder builder = factory.newDocumentBuilder();
            Document doc = builder.parse(new ByteArrayInputStream(xml));

            applyParagraphRewrites(doc, patch.paragraphRewrites);
            applyTable(doc, patch);

            TransformerFactory tf = TransformerFactory.newInstance();
            Transformer transformer = tf.newTransformer();
            transformer.setOutputProperty(OutputKeys.ENCODING, "UTF-8");
            transformer.setOutputProperty(OutputKeys.INDENT, "no");
            transformer.setOutputProperty(OutputKeys.STANDALONE, "yes");
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            transformer.transform(new DOMSource(doc), new StreamResult(out));
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("生成陶片重量统计表 Word 失败：" + e.getMessage(), e);
        }
    }

    /** 段落改写：整段取纯文本 → 字符串替换 → 合并为单个 run 写回 */
    private static void applyParagraphRewrites(Document doc, List<ParagraphRewrite> rules) {
        if (rules == null || rules.isEmpty()) {
            return;
        }
        NodeList paragraphs = doc.getElementsByTagName("w:p");
        for (int i = 0; i < paragraphs.getLength(); i++) {
            Element p = (Element) paragraphs.item(i);
            // 跳过表格内段落：表格内容由表格填充逻辑负责
            if (hasAncestorTag(p, "w:tbl")) {
                continue;
            }
            String text = readText(p);
            if (text == null || text.isEmpty()) {
                continue;
            }
            for (ParagraphRewrite rule : rules) {
                if (!text.startsWith(rule.startsWith)) {
                    continue;
                }
                String replaced = text;
                for (Map.Entry<String, String> entry : rule.replacements.entrySet()) {
                    if (entry.getKey() != null && replaced.contains(entry.getKey())) {
                        replaced = replaced.replace(entry.getKey(), entry.getValue() == null ? "" : entry.getValue());
                    }
                }
                for (Map.Entry<String, String> entry : rule.regexReplacements.entrySet()) {
                    replaced = regexReplace(replaced, entry.getKey(), entry.getValue());
                }
                if (!replaced.equals(text)) {
                    setParagraphText(p, replaced);
                }
                break;
            }
        }
    }

    /**
     * 正则替换（替换文本中的 $1 等捕获组会被替换为实际值）
     * <p>用 appendReplacement 手工拼接，保证 $1 捕获组能正确回填；
     * 替换文本中的字面 $ 需写成 $$。</p>
     */
    private static String regexReplace(String text, String regex, String replacement) {
        if (text == null || regex == null) {
            return text;
        }
        try {
            java.util.regex.Matcher m = java.util.regex.Pattern.compile(regex).matcher(text);
            StringBuffer sb = new StringBuffer();
            while (m.find()) {
                String rep = replacement == null ? "" : replacement;
                // 反向引用 $n 用组值替换，字面 $ 转义为 $$
                StringBuilder out = new StringBuilder();
                for (int i = 0; i < rep.length(); i++) {
                    char ch = rep.charAt(i);
                    if (ch == '$' && i + 1 < rep.length()) {
                        char nx = rep.charAt(i + 1);
                        if (nx >= '0' && nx <= '9') {
                            int gi = nx - '0';
                            if (gi <= m.groupCount()) {
                                out.append(m.group(gi));
                                i++;
                                continue;
                            }
                        } else if (nx == '$') {
                            out.append('$');
                            i++;
                            continue;
                        }
                    }
                    out.append(ch);
                }
                m.appendReplacement(sb, out.toString());
            }
            m.appendTail(sb);
            return sb.toString();
        } catch (Exception e) {
            return text;
        }
    }

    /** 表格填充：纹饰数据行 + 汇总区四行 */
    private static void applyTable(Document doc, DocPatch patch) {
        // 空白模板（无纹饰填充内容）时保持表格原样：只改写抬头段落
        if (patch.patternFills == null || patch.patternFills.isEmpty()) {
            return;
        }
        Element table = firstElement(doc, "w:tbl");
        if (table == null) {
            return;
        }
        List<Element> rows = directChildren(table, "w:tr");
        // 数据行：单元格个数为 18 的连续行
        List<Element> dataRows = new ArrayList<Element>();
        for (Element row : rows) {
            if (row.getElementsByTagName("w:tc").getLength() == DATA_ROW_CELL_COUNT) {
                dataRows.add(row);
            }
        }
        if (dataRows.isEmpty()) {
            return;
        }

        /* ★★★ 数据行的行集合与行序完全由数据决定，不由模板固定行决定 ★★★
           模板里预置的 9 个纹饰行（素面/中绳纹/…）只是版式占位：
           行数多于模板时克隆补插，少于模板时删除多余行，
           然后按 patternFills 的顺序「按位置」填充并改写纹饰名。
           这样 Word 里的行与网页矩阵、与用户剪贴板内容三者完全一致。 */
        int target = patch.patternFills.size();
        // ① 行数多于目标：从末尾删掉多余行（vMerge=continue 的行随之删除，合并区自然收缩）
        while (dataRows.size() > target) {
            Element last = dataRows.remove(dataRows.size() - 1);
            Node parent = last.getParentNode();
            if (parent != null) {
                parent.removeChild(last);
            }
        }
        // ② 行数少于目标：克隆最后一行数据行补插
        //   （克隆行首格是 vMerge=continue，正好把左侧竖排「纹饰」列的合并区延伸一行）
        while (dataRows.size() < target) {
            Element last = dataRows.get(dataRows.size() - 1);
            Element cloned = cloneDataRow(last, table);
            if (cloned == null) {
                break;
            }
            dataRows.add(cloned);
        }
        // ③ 按位置填充（顺序即剪贴板中的顺序，纹饰名一并改写）
        for (int i = 0; i < target && i < dataRows.size(); i++) {
            fillDataRow(dataRows.get(i), patch.patternFills.get(i));
        }

        // 汇总区四行：增删/克隆行已改变表格结构，须重新取行列表再定位（否则索引错位）
        rows = directChildren(table, "w:tr");
        Element lastDataRow = dataRows.get(dataRows.size() - 1);
        int lastDataIndex = rows.indexOf(lastDataRow);
        if (lastDataIndex < 0) {
            return;
        }
        List<Element> summaryRows = new ArrayList<Element>();
        for (int i = lastDataIndex + 1; i < rows.size(); i++) {
            summaryRows.add(rows.get(i));
        }
        if (summaryRows.size() < 4) {
            return;
        }
        Element subtotalRow = summaryRows.get(SUMMARY_SUBTOTAL);
        for (int i = 0; i < 14; i++) {
            setCellText(cellAt(subtotalRow, 1 + i), patch.columnSubtotals[i]);
        }
        setCellText(cellAt(subtotalRow, 15), patch.grandTotal);
        setCellText(cellAt(subtotalRow, 16), patch.grandPct);

        Element columnPctRow = summaryRows.get(SUMMARY_COLUMN_PCT);
        for (int i = 0; i < 14; i++) {
            setCellText(cellAt(columnPctRow, 1 + i), patch.columnPcts[i]);
        }

        Element groupTotalRow = summaryRows.get(SUMMARY_GROUP_TOTAL);
        setCellText(cellAt(groupTotalRow, 1), patch.groupTotal1);
        setCellText(cellAt(groupTotalRow, 2), patch.groupTotal2);

        Element groupPctRow = summaryRows.get(SUMMARY_GROUP_PCT);
        setCellText(cellAt(groupPctRow, 1), patch.groupPct1);
        setCellText(cellAt(groupPctRow, 2), patch.groupPct2);
    }

    /** 克隆最后一行数据行并插入其后（用于模板中不存在的纹饰） */
    private static Element cloneDataRow(Element source, Element table) {
        if (source == null) {
            return null;
        }
        Node clone = source.cloneNode(true);
        table.insertBefore(clone, source.getNextSibling());
        return (Element) clone;
    }

    /**
     * 填充一行数据（纹饰名 + 14 个陶色值 + 行合计 + 行百分比）
     */
    private static void fillDataRow(Element row, PatternFill fill) {
        if (row == null || fill == null) {
            return;
        }
        setCellText(cellAt(row, CELL_PATTERN_NAME), fill.patternName);
        for (int i = 0; i < 14; i++) {
            setCellText(cellAt(row, CELL_FIRST_VALUE + i), fill.colorValues[i]);
        }
        setCellText(cellAt(row, CELL_ROW_TOTAL), fill.rowTotal);
        setCellText(cellAt(row, CELL_ROW_PCT), fill.rowPct);
    }

    /** 取行内第 index 个单元格 */
    private static Element cellAt(Element row, int index) {
        NodeList cells = row.getElementsByTagName("w:tc");
        if (index < 0 || index >= cells.getLength()) {
            return null;
        }
        return (Element) cells.item(index);
    }

    /** 读取元素纯文本 */
    private static String readText(Element element) {
        StringBuilder sb = new StringBuilder();
        NodeList texts = element.getElementsByTagName("w:t");
        for (int i = 0; i < texts.getLength(); i++) {
            Node node = texts.item(i);
            String value = node.getTextContent();
            if (value != null) {
                sb.append(value);
            }
        }
        return sb.toString();
    }

    /**
     * 覆盖单元格文本
     * <p>已有文字的单元格：改写首个 run 的文本、删除其余 run，保留原字号字色；
     * 空单元格：新建 run，字号字色取自单元格段落属性（与模板一致）。</p>
     */
    private static void setCellText(Element cell, String text) {
        if (cell == null) {
            return;
        }
        String value = text == null ? "" : text.trim();
        Element paragraph = firstDirectChild(cell, "w:p");
        if (paragraph == null) {
            NodeList ps = cell.getElementsByTagName("w:p");
            paragraph = ps.getLength() > 0 ? (Element) ps.item(0) : null;
        }
        if (paragraph == null) {
            return;
        }
        List<Node> runs = new ArrayList<Node>();
        NodeList children = paragraph.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            Node node = children.item(i);
            if ("w:r".equals(node.getNodeName())) {
                runs.add(node);
            }
        }
        if (runs.isEmpty()) {
            // 空单元格：新建 run，字号字色沿用段落属性
            Element run = cell.getOwnerDocument().createElement("w:r");
            Element rPr = paragraphRPr(paragraph);
            if (rPr != null) {
                run.appendChild(rPr.cloneNode(true));
            }
            if (value.isEmpty()) {
                return;
            }
            Element t = cell.getOwnerDocument().createElement("w:t");
            t.setAttribute("xml:space", "preserve");
            t.appendChild(cell.getOwnerDocument().createTextNode(value));
            run.appendChild(t);
            paragraph.appendChild(run);
            return;
        }
        // 已有 run：改写首个 run 的文字，删除其余 run
        Element first = (Element) runs.get(0);
        NodeList ts = first.getElementsByTagName("w:t");
        for (int i = 0; i < ts.getLength(); i++) {
            Node node = ts.item(i);
            if (i == 0) {
                node.setTextContent(value);
                // ★ 保留空格：数值/抬头文字中常含连续空格，未声明 xml:space="preserve" 时 Word 会折叠
                ((Element) node).setAttribute("xml:space", "preserve");
            } else {
                node.getParentNode().removeChild(node);
            }
        }
        if (ts.getLength() == 0 && !value.isEmpty()) {
            Element t = cell.getOwnerDocument().createElement("w:t");
            t.setAttribute("xml:space", "preserve");
            t.appendChild(cell.getOwnerDocument().createTextNode(value));
            first.appendChild(t);
        }
        for (int i = 1; i < runs.size(); i++) {
            paragraph.removeChild(runs.get(i));
        }
    }

    /** 覆盖整段文本（合并为单个 run，保留首个 run 的属性） */
    private static void setParagraphText(Element paragraph, String text) {
        List<Node> runs = new ArrayList<Node>();
        NodeList children = paragraph.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            Node node = children.item(i);
            if ("w:r".equals(node.getNodeName())) {
                runs.add(node);
            }
        }
        if (runs.isEmpty()) {
            Element run = paragraph.getOwnerDocument().createElement("w:r");
            Element rPr = paragraphRPr(paragraph);
            if (rPr != null) {
                run.appendChild(rPr.cloneNode(true));
            }
            Element t = paragraph.getOwnerDocument().createElement("w:t");
            t.setAttribute("xml:space", "preserve");
            t.appendChild(paragraph.getOwnerDocument().createTextNode(text));
            run.appendChild(t);
            paragraph.appendChild(run);
            return;
        }
        Element first = (Element) runs.get(0);
        NodeList ts = first.getElementsByTagName("w:t");
        if (ts.getLength() > 0) {
            ts.item(0).setTextContent(text);
            // ★ 保留空格：抬头信息行靠连续空格排版，未声明 xml:space="preserve" 时 Word 会折叠为空
            ((Element) ts.item(0)).setAttribute("xml:space", "preserve");
            for (int i = 1; i < ts.getLength(); i++) {
                ts.item(i).getParentNode().removeChild(ts.item(i));
            }
        } else {
            Element t = paragraph.getOwnerDocument().createElement("w:t");
            t.setAttribute("xml:space", "preserve");
            t.appendChild(paragraph.getOwnerDocument().createTextNode(text));
            first.appendChild(t);
        }
        for (int i = 1; i < runs.size(); i++) {
            paragraph.removeChild(runs.get(i));
        }
    }

    /** 取段落属性中的 run 属性（字号字色） */
    private static Element paragraphRPr(Element paragraph) {
        Element pPr = firstDirectChild(paragraph, "w:pPr");
        if (pPr == null) {
            return null;
        }
        return firstDirectChild(pPr, "w:rPr");
    }

    /** 判断元素是否位于指定标签的祖先内 */
    private static boolean hasAncestorTag(Element element, String tagName) {
        Node parent = element.getParentNode();
        while (parent != null && parent instanceof Element) {
            if (tagName.equals(parent.getNodeName())) {
                return true;
            }
            parent = parent.getParentNode();
        }
        return false;
    }

    /** 取文档中第一个指定标签的元素 */
    private static Element firstElement(Document doc, String tagName) {
        NodeList list = doc.getElementsByTagName(tagName);
        return list.getLength() > 0 ? (Element) list.item(0) : null;
    }

    /** 取直接子元素 */
    private static Element firstDirectChild(Element parent, String tagName) {
        NodeList children = parent.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            Node node = children.item(i);
            if (tagName.equals(node.getNodeName())) {
                return (Element) node;
            }
        }
        return null;
    }

    /** 取全部直接子元素（指定标签） */
    private static List<Element> directChildren(Element parent, String tagName) {
        List<Element> result = new ArrayList<Element>();
        NodeList children = parent.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            Node node = children.item(i);
            if (tagName.equals(node.getNodeName())) {
                result.add((Element) node);
            }
        }
        return result;
    }

    /** 打包为 zip（docx 本质是 zip） */
    private static byte[] writeZip(Map<String, byte[]> parts) {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        try {
            ZipOutputStream zos = new ZipOutputStream(bos);
            for (Map.Entry<String, byte[]> entry : parts.entrySet()) {
                zos.putNextEntry(new ZipEntry(entry.getKey()));
                zos.write(entry.getValue());
                zos.closeEntry();
            }
            zos.finish();
            zos.close();
        } catch (Exception e) {
            throw new IllegalStateException("打包陶片重量统计表 Word 失败：" + e.getMessage(), e);
        } finally {
            closeQuietly(bos);
        }
        return bos.toByteArray();
    }

    /** 读取流全部内容 */
    private static byte[] readAll(InputStream in) throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int len;
        while ((len = in.read(buf)) > 0) {
            bos.write(buf, 0, len);
        }
        return bos.toByteArray();
    }

    /** 安静关闭 */
    private static void closeQuietly(Closeable c) {
        if (c != null) {
            try {
                c.close();
            } catch (Exception ignored) {
                // 忽略关闭异常
            }
        }
    }
}
