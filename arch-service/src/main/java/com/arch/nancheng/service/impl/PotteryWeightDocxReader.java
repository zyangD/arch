package com.arch.nancheng.service.impl;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.Closeable;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * 陶片重量统计表 Word（.docx）表格读取器
 *
 * <p><b>用途</b>：把用户填写好的「陶片重量统计表」Word 附件读成表格文本（TSV），
 * 交由前端解析器按固定列模型解析（列固定 10 列，纹饰行由文档决定）。</p>
 *
 * <p><b>不引入任何第三方依赖</b>：解包用 JDK 自带 {@code java.util.zip}，
 * 解析 XML 用 JDK 自带 {@code javax.xml} DOM —— 与 {@link PotteryWeightDocxBuilder} 风格一致。</p>
 *
 * <p><b>★ 合并单元格展开规则（与「从 Excel 复制到剪贴板」的行为一致）</b>：
 * <ul>
 *   <li>{@code w:gridSpan}（横向合并）→ 该格内容向右铺满其跨越的列；</li>
 *   <li>{@code w:vMerge}（纵向合并）→ {@code restart} 记录该列的合并区内容，
 *       后续 {@code continue} 行的同列继承该内容（即 Word 实际显示的效果）。</li>
 * </ul>
 * 展开后得到规整网格，表头行/数据行/汇总行的列位与网页矩阵、Word 模板严格一致。</p>
 *
 * <p><b>★ 单元格内换行</b>：Word 单元格内可以有换行（如「合\n计」「黑皮\n红褐胎」、
 * 斜线角标「\n陶色\n纹饰」）。这些换行若原样写入 TSV 会破坏行列结构，
 * 故统一替换为<b>垂直制表符（{@code \u000B}）</b> —— 与 Excel 复制到剪贴板时的行为相同，
 * 前端解析器归一化文本时会把它当空白去掉。</p>
 *
 * <p><b>★ XML 解析采用非命名空间感知模式</b>：OOXML 大量使用 {@code mc:Ignorable} 这类
 * 「属性值里引用前缀」的做法，命名空间感知模式下标签名带前缀反而匹配不上。</p>
 */
public final class PotteryWeightDocxReader {

    /** docx 中的正文部件名 */
    private static final String DOCUMENT_XML = "word/document.xml";

    /** 单元格内换行的替代符：垂直制表符（与 Excel 复制到剪贴板时的行为一致） */
    private static final String CELL_BREAK = "\u000B";

    /** 表格识别用的表头关键词（归一化后比对） */
    private static final String[] TABLE_HEADER_KEYWORDS = {"陶质", "陶色", "纹饰"};

    private PotteryWeightDocxReader() {
    }

    /**
     * 从 docx 字节流中提取「陶片重量统计表」表格，转成 TSV 文本
     *
     * @param docxBytes docx 文件字节
     * @return TSV 文本（制表符分列、换行分行）
     * @throws IllegalArgumentException 文件不是合法 docx、或文档中没有可识别的表格
     */
    public static String extractTableTsv(byte[] docxBytes) {
        if (docxBytes == null || docxBytes.length == 0) {
            throw new IllegalArgumentException("上传文件不能为空");
        }
        byte[] xml = readPart(docxBytes, DOCUMENT_XML);
        if (xml == null) {
            throw new IllegalArgumentException("文件不是有效的 Word 文档（缺少 word/document.xml），请上传 .docx 文件");
        }
        Document doc = parse(xml);
        Element table = findPotteryTable(doc);
        if (table == null) {
            throw new IllegalArgumentException("文档中未找到「陶片重量统计表」表格，请确认上传的是填写好的陶片重量统计表 Word 文件");
        }
        List<List<String>> grid = expandTable(table);
        if (grid.isEmpty()) {
            throw new IllegalArgumentException("文档中的表格没有内容，无法导入");
        }
        StringBuilder sb = new StringBuilder();
        for (int r = 0; r < grid.size(); r++) {
            List<String> row = grid.get(r);
            for (int c = 0; c < row.size(); c++) {
                if (c > 0) {
                    sb.append('\t');
                }
                sb.append(row.get(c));
            }
            if (r < grid.size() - 1) {
                sb.append('\n');
            }
        }
        return sb.toString();
    }

    /* ---------------- docx 解包与 XML 解析 ---------------- */

    /** 从 docx（zip）中读取指定部件的字节 */
    private static byte[] readPart(byte[] docxBytes, String partName) {
        ZipInputStream zis = null;
        try {
            zis = new ZipInputStream(new ByteArrayInputStream(docxBytes));
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                if (entry.isDirectory()) {
                    continue;
                }
                if (partName.equals(entry.getName())) {
                    return readAll(zis);
                }
            }
            return null;
        } catch (Exception e) {
            throw new IllegalArgumentException("读取 Word 文件失败：" + e.getMessage());
        } finally {
            closeQuietly(zis);
        }
    }

    /** 解析 XML（非命名空间感知） */
    private static Document parse(byte[] xml) {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(false);
            factory.setExpandEntityReferences(false);
            DocumentBuilder builder = factory.newDocumentBuilder();
            return builder.parse(new ByteArrayInputStream(xml));
        } catch (Exception e) {
            throw new IllegalArgumentException("解析 Word 文档失败：" + e.getMessage());
        }
    }

    /* ---------------- 表格定位 ---------------- */

    /**
     * 在文档中找出「陶片重量统计表」表格
     * <p>判据：表格纯文本归一化后含「陶质」「陶色」「纹饰」之一；
     * 文档可能有多个表格，取第一个命中的。</p>
     */
    private static Element findPotteryTable(Document doc) {
        NodeList tables = doc.getElementsByTagName("w:tbl");
        for (int i = 0; i < tables.getLength(); i++) {
            Element table = (Element) tables.item(i);
            String text = normalize(readTableText(table));
            for (String key : TABLE_HEADER_KEYWORDS) {
                if (text.contains(key)) {
                    return table;
                }
            }
        }
        return null;
    }

    /** 读取表格全部文本 */
    private static String readTableText(Element table) {
        StringBuilder sb = new StringBuilder();
        NodeList rows = table.getElementsByTagName("w:tr");
        for (int i = 0; i < rows.getLength(); i++) {
            Element row = (Element) rows.item(i);
            NodeList cells = row.getElementsByTagName("w:tc");
            for (int j = 0; j < cells.getLength(); j++) {
                sb.append(readCellText((Element) cells.item(j))).append(' ');
            }
        }
        return sb.toString();
    }

    /* ---------------- 合并单元格展开 ---------------- */

    /**
     * 把表格展开为规整网格（处理横向合并与纵向合并）
     *
     * @param table 表格元素
     * @return 每行的列文本（各行列数一致）
     */
    private static List<List<String>> expandTable(Element table) {
        List<Element> rows = directChildren(table, "w:tr");
        List<List<String>> grid = new ArrayList<List<String>>();
        // 列下标 → 当前纵向合并区的内容（vMerge=restart 记录，continue 继承）
        Map<Integer, String> vMergeValues = new HashMap<Integer, String>();

        for (int r = 0; r < rows.size(); r++) {
            Element row = rows.get(r);
            List<String> cells = new ArrayList<String>();
            int col = 0;
            NodeList tcs = row.getElementsByTagName("w:tc");
            for (int i = 0; i < tcs.getLength(); i++) {
                Element tc = (Element) tcs.item(i);
                int span = readGridSpan(tc);
                String vMerge = readVMerge(tc);
                String text = readCellText(tc);

                if ("continue".equals(vMerge)) {
                    // 纵向合并的续行：继承合并区内容（Word 实际显示的就是上方那格）
                    for (int k = 0; k < span; k++) {
                        String inherited = vMergeValues.get(col + k);
                        text = inherited != null ? inherited : text;
                    }
                } else if ("restart".equals(vMerge)) {
                    for (int k = 0; k < span; k++) {
                        vMergeValues.put(col + k, text);
                    }
                } else {
                    // 普通格：结束该列的合并区
                    for (int k = 0; k < span; k++) {
                        vMergeValues.remove(col + k);
                    }
                }

                for (int k = 0; k < span; k++) {
                    cells.add(text);
                }
                col += span;
            }
            grid.add(cells);
        }

        // 各行补齐到相同列数（避免 TSV 行长度不一）
        int width = 0;
        for (List<String> row : grid) {
            if (row.size() > width) {
                width = row.size();
            }
        }
        for (List<String> row : grid) {
            while (row.size() < width) {
                row.add("");
            }
        }
        return grid;
    }

    /** 读取横向合并跨度（w:gridSpan），无则返回 1 */
    private static int readGridSpan(Element tc) {
        Element tcPr = firstDirectChild(tc, "w:tcPr");
        if (tcPr == null) {
            return 1;
        }
        Element span = firstDirectChild(tcPr, "w:gridSpan");
        if (span == null) {
            return 1;
        }
        String val = span.getAttribute("w:val");
        if (val == null || val.trim().isEmpty()) {
            return 1;
        }
        try {
            int n = Integer.parseInt(val.trim());
            return n > 0 ? n : 1;
        } catch (NumberFormatException e) {
            return 1;
        }
    }

    /** 读取纵向合并标记：null=无、restart、continue */
    private static String readVMerge(Element tc) {
        Element tcPr = firstDirectChild(tc, "w:tcPr");
        if (tcPr == null) {
            return null;
        }
        Element vm = firstDirectChild(tcPr, "w:vMerge");
        if (vm == null) {
            return null;
        }
        String val = vm.getAttribute("w:val");
        if (val == null || val.trim().isEmpty()) {
            // 无 w:val 时，w:vMerge 存在即表示续行
            return "continue";
        }
        val = val.trim();
        if ("restart".equals(val)) {
            return "restart";
        }
        return "continue";
    }

    /* ---------------- 文本提取 ---------------- */

    /**
     * 读取单元格文本
     * <p>按文档顺序遍历：{@code w:t} 取文本、{@code w:br} 记为换行、{@code w:tab} 记为制表符、
     * 段落之间以换行分隔。单元格内换行随后统一替换为垂直制表符。</p>
     */
    private static String readCellText(Element tc) {
        StringBuilder sb = new StringBuilder();
        NodeList children = tc.getChildNodes();
        boolean firstParagraph = true;
        for (int i = 0; i < children.getLength(); i++) {
            Node node = children.item(i);
            if (!"w:p".equals(node.getNodeName())) {
                continue;
            }
            if (!firstParagraph) {
                sb.append('\n');
            }
            firstParagraph = false;
            collectText(node, sb);
        }
        String text = sb.toString();
        // 单元格内换行 → 垂直制表符（不破坏 TSV 的行列结构）
        text = text.replace("\r", "").replace("\n", CELL_BREAK);
        // 单元格内的制表符会破坏 TSV 列分隔，统一换成空格
        text = text.replace('\t', ' ');
        return text;
    }

    /** 按文档顺序收集节点文本 */
    private static void collectText(Node node, StringBuilder sb) {
        NodeList children = node.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            Node child = children.item(i);
            String name = child.getNodeName();
            if ("w:t".equals(name)) {
                String value = child.getTextContent();
                if (value != null) {
                    sb.append(value);
                }
            } else if ("w:br".equals(name) || "w:cr".equals(name)) {
                sb.append('\n');
            } else if ("w:tab".equals(name)) {
                sb.append('\t');
            } else {
                collectText(child, sb);
            }
        }
    }

    /** 归一化：去所有空白字符 */
    private static String normalize(String text) {
        if (text == null) {
            return "";
        }
        return text.replaceAll("[\\s\\u00a0\\u3000]+", "");
    }

    /* ---------------- 通用工具 ---------------- */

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

    /** 取第一个直接子元素（指定标签），没有则返回 null */
    private static Element firstDirectChild(Element parent, String tagName) {
        if (parent == null) {
            return null;
        }
        NodeList children = parent.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            Node node = children.item(i);
            if (tagName.equals(node.getNodeName())) {
                return (Element) node;
            }
        }
        return null;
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
