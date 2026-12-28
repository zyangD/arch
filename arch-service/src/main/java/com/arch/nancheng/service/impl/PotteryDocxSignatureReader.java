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
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * 陶片统计表 Word（.docx）页尾签名信息读取器
 *
 * <p>从文档表格下方的段落中提取「统计人 / 填表时间 / 审核人（审核者）」三项信息，
 * 在导入统计表时一并落库，供「下载统计表」回填文档页尾。</p>
 *
 * <p>典型原文（F4陶片数量统计表.docx）：
 * {@code 统计人：张孝阳          填表时间：2024.12.29            审核者：}</p>
 *
 * <p>与 {@code Pottery*DocxReader} 一致：仅用 JDK 自带 zip + DOM，非命名空间感知模式解析。</p>
 */
public final class PotteryDocxSignatureReader {

    private static final String DOCUMENT_XML = "word/document.xml";

    /** 按标签分段提取：命中任一标签，取到下一个标签或文本结尾 */
    private static final Pattern SIGNATURE_PATTERN = Pattern.compile(
            "(统计人|填表时间|填表日期|审核人|审核者)\\s*[：:]\\s*(.*?)(?=\\s*(?:统计人|填表时间|填表日期|审核人|审核者)\\s*[：:]|$)",
            Pattern.DOTALL);

    private PotteryDocxSignatureReader() {
    }

    /** 页尾签名三项信息（值为空字符串表示文档中该项为空） */
    public static final class Signature {
        public final String statistician;
        public final String fillTime;
        public final String reviewer;

        public Signature(String statistician, String fillTime, String reviewer) {
            this.statistician = statistician == null ? "" : statistician.trim();
            this.fillTime = fillTime == null ? "" : fillTime.trim();
            this.reviewer = reviewer == null ? "" : reviewer.trim();
        }

        /** 是否至少识别到一项非空信息 */
        public boolean hasAny() {
            return !statistician.isEmpty() || !fillTime.isEmpty() || !reviewer.isEmpty();
        }
    }

    /**
     * 提取 docx 中的统计人 / 填表时间 / 审核人
     *
     * @param docxBytes docx 文件字节
     * @return 三项签名信息；非合法 docx 或未找到签名标签时返回全空对象（不阻断导入主流程）
     */
    public static Signature extract(byte[] docxBytes) {
        if (docxBytes == null || docxBytes.length == 0) {
            return new Signature("", "", "");
        }
        byte[] xml = readPart(docxBytes, DOCUMENT_XML);
        if (xml == null) {
            return new Signature("", "", "");
        }
        String bodyText = readBodyParagraphs(parse(xml));
        if (bodyText == null || bodyText.isEmpty()) {
            return new Signature("", "", "");
        }
        String statistician = "";
        String fillTime = "";
        String reviewer = "";
        Matcher m = SIGNATURE_PATTERN.matcher(bodyText);
        while (m.find()) {
            String label = m.group(1);
            String value = trimValue(m.group(2));
            if ("统计人".equals(label)) {
                statistician = value;
            } else if ("填表时间".equals(label) || "填表日期".equals(label)) {
                fillTime = value;
            } else {
                reviewer = value;
            }
        }
        return new Signature(statistician, fillTime, reviewer);
    }

    /** 只收集正文顶层段落（跳过表格内单元格），段落间以空格连接 */
    private static String readBodyParagraphs(Document doc) {
        Element body = firstDirectChild(doc.getDocumentElement(), "w:body");
        Element scope = body != null ? body : doc.getDocumentElement();
        if (scope == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        NodeList children = scope.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            Node node = children.item(i);
            if (!"w:p".equals(node.getNodeName())) {
                continue;
            }
            collectText(node, sb);
            sb.append(' ');
        }
        return sb.toString().replace('\u00a0', ' ').replace('\u3000', ' ');
    }

    /** 按文档顺序收集段落文本 */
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
            } else if ("w:br".equals(name) || "w:cr".equals(name) || "w:tab".equals(name)) {
                sb.append(' ');
            } else {
                collectText(child, sb);
            }
        }
    }

    /** 清理值：去首尾空白与全角空格，并压缩内部连续空白 */
    private static String trimValue(String value) {
        if (value == null) {
            return "";
        }
        return value.replace('\u00a0', ' ').replace('\u3000', ' ')
                .replaceAll("\\s+", " ").trim();
    }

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

    private static byte[] readPart(byte[] docxBytes, String partName) {
        ZipInputStream zis = null;
        try {
            zis = new ZipInputStream(new ByteArrayInputStream(docxBytes));
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                if (!entry.isDirectory() && partName.equals(entry.getName())) {
                    return readAll(zis);
                }
            }
            return null;
        } catch (Exception e) {
            return null;
        } finally {
            closeQuietly(zis);
        }
    }

    private static Document parse(byte[] xml) {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(false);
            factory.setExpandEntityReferences(false);
            return factory.newDocumentBuilder().parse(new ByteArrayInputStream(xml));
        } catch (Exception e) {
            return null;
        }
    }

    private static byte[] readAll(InputStream in) throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int len;
        while ((len = in.read(buf)) > 0) {
            bos.write(buf, 0, len);
        }
        return bos.toByteArray();
    }

    private static void closeQuietly(Closeable c) {
        if (c != null) {
            try {
                c.close();
            } catch (Exception ignored) {
                // 忽略
            }
        }
    }

}
