package com.arch.nancheng.service.impl;

import org.w3c.dom.*;
import javax.xml.parsers.*;
import java.io.*;
import java.util.*;
import java.util.zip.*;

/**
 * 瓦片/砖块统计表 Word(.docx) 读取器
 * <p>解包用 JDK zip，XML 解析用 JDK DOM（非命名空间感知），无第三方依赖。
 * 合并单元格展开规则与 PotteryCountDocxReader 一致：gridSpan 横向铺满、vMerge 纵向继承。</p>
 * <p>按 statType 选表：1=瓦片表（含「瓦片」或「纹饰」关键词的表格，取列数最多者），
 * 2=砖块表（含「砖」且不含「纹饰」的表格）。为稳妥同时支持按表格序号回退。</p>
 */
public final class BrickTileDocxReader {

    private static final String DOCUMENT_XML = "word/document.xml";
    private static final String CELL_BREAK = "\u000B";

    private BrickTileDocxReader() {}

    /**
     * @param docxBytes docx 字节
     * @param statType 1=瓦片 2=砖块
     * @return TSV 文本
     */
    public static String extractTableTsv(byte[] docxBytes, int statType) {
        if (docxBytes == null || docxBytes.length == 0) {
            throw new IllegalArgumentException("上传文件不能为空");
        }
        byte[] xml = readPart(docxBytes, DOCUMENT_XML);
        if (xml == null) {
            throw new IllegalArgumentException("文件不是有效的 Word 文档（缺少 word/document.xml），请上传 .docx 文件");
        }
        Document doc = parse(xml);
        List<Element> tables = directChildrenByTag(doc, "w:tbl");
        if (tables == null || tables.isEmpty()) {
            throw new IllegalArgumentException("文档中未找到表格，请确认上传的是填写好的统计表 Word 文件");
        }
        Element target = pickTable(tables, statType);
        List<List<String>> grid = expandTable(target);
        if (grid.isEmpty()) throw new IllegalArgumentException("表格没有内容，无法导入");
        StringBuilder sb = new StringBuilder();
        for (int r = 0; r < grid.size(); r++) {
            List<String> row = grid.get(r);
            for (int c = 0; c < row.size(); c++) {
                if (c > 0) sb.append('\t');
                sb.append(row.get(c));
            }
            if (r < grid.size() - 1) sb.append('\n');
        }
        return sb.toString();
    }

    /** 选表：瓦片表含「纹饰」且「瓦」；砖块表不含「纹饰」但含「砖」。回退按序号。 */
    private static Element pickTable(List<Element> tables, int statType) {
        Element fallback = null;
        for (Element t : tables) {
            String text = normalize(readTableText(t));
            if (statType == 1) {
                if (text.contains("瓦") && text.contains("纹饰")) return t;
            } else {
                if (text.contains("砖") && !text.contains("纹饰")) return t;
            }
            if (fallback == null) fallback = t;
        }
        // 回退：按序号（瓦片=第0张，砖块=第1张）
        int idx = (statType == 1) ? 0 : (tables.size() > 1 ? 1 : 0);
        return idx < tables.size() ? tables.get(idx) : (fallback != null ? fallback : tables.get(0));
    }

    /* ---- docx 解包/XML ---- */
    private static byte[] readPart(byte[] docxBytes, String partName) {
        ZipInputStream zis = null;
        try {
            zis = new ZipInputStream(new ByteArrayInputStream(docxBytes));
            ZipEntry e;
            while ((e = zis.getNextEntry()) != null) {
                if (!e.isDirectory() && partName.equals(e.getName())) return readAll(zis);
            }
            return null;
        } catch (Exception ex) {
            throw new IllegalArgumentException("读取 Word 文件失败：" + ex.getMessage());
        } finally { closeQuietly(zis); }
    }

    private static Document parse(byte[] xml) {
        try {
            DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
            f.setNamespaceAware(false);
            f.setExpandEntityReferences(false);
            return f.newDocumentBuilder().parse(new ByteArrayInputStream(xml));
        } catch (Exception e) {
            throw new IllegalArgumentException("解析 Word 文档失败：" + e.getMessage());
        }
    }

    /* ---- 表格展开 ---- */
    private static List<List<String>> expandTable(Element table) {
        List<Element> rows = directChildren(table, "w:tr");
        List<List<String>> grid = new ArrayList<List<String>>();
        Map<Integer, String> vMerge = new HashMap<Integer, String>();
        for (Element row : rows) {
            List<String> cells = new ArrayList<String>();
            int col = 0;
            NodeList tcs = row.getElementsByTagName("w:tc");
            for (int i = 0; i < tcs.getLength(); i++) {
                Element tc = (Element) tcs.item(i);
                int span = readGridSpan(tc);
                String vm = readVMerge(tc);
                String text = readCellText(tc);
                if ("continue".equals(vm)) {
                    for (int k = 0; k < span; k++) {
                        String inh = vMerge.get(col + k);
                        if (inh != null && !inh.trim().isEmpty()) text = inh;
                    }
                } else if ("restart".equals(vm)) {
                    for (int k = 0; k < span; k++) vMerge.put(col + k, text);
                } else {
                    for (int k = 0; k < span; k++) vMerge.remove(col + k);
                }
                for (int k = 0; k < span; k++) cells.add(text);
                col += span;
            }
            grid.add(cells);
        }
        int width = 0;
        for (List<String> r : grid) width = Math.max(width, r.size());
        for (List<String> r : grid) while (r.size() < width) r.add("");
        return grid;
    }

    private static int readGridSpan(Element tc) {
        Element pr = firstChild(tc, "w:tcPr");
        if (pr == null) return 1;
        Element sp = firstChild(pr, "w:gridSpan");
        if (sp == null) return 1;
        try { int n = Integer.parseInt(sp.getAttribute("w:val").trim()); return n > 0 ? n : 1; }
        catch (Exception e) { return 1; }
    }

    private static String readVMerge(Element tc) {
        Element pr = firstChild(tc, "w:tcPr");
        if (pr == null) return null;
        Element vm = firstChild(pr, "w:vMerge");
        if (vm == null) return null;
        String v = vm.getAttribute("w:val");
        return "restart".equals(v == null ? "" : v.trim()) ? "restart" : "continue";
    }

    private static String readCellText(Element tc) {
        StringBuilder sb = new StringBuilder();
        NodeList children = tc.getChildNodes();
        boolean first = true;
        for (int i = 0; i < children.getLength(); i++) {
            Node n = children.item(i);
            if (!"w:p".equals(n.getNodeName())) continue;
            if (!first) sb.append('\n');
            first = false;
            collect(n, sb);
        }
        return sb.toString().replace("\r", "").replace("\n", CELL_BREAK).replace('\t', ' ');
    }

    private static void collect(Node node, StringBuilder sb) {
        NodeList cs = node.getChildNodes();
        for (int i = 0; i < cs.getLength(); i++) {
            Node c = cs.item(i);
            String n = c.getNodeName();
            if ("w:t".equals(n)) {
                String v = c.getTextContent();
                if (v != null) sb.append(v);
            } else if ("w:br".equals(n) || "w:cr".equals(n)) {
                sb.append('\n');
            } else if ("w:tab".equals(n)) {
                sb.append('\t');
            } else {
                collect(c, sb);
            }
        }
    }

    private static String readTableText(Element table) {
        StringBuilder sb = new StringBuilder();
        NodeList rows = table.getElementsByTagName("w:tr");
        for (int i = 0; i < rows.getLength(); i++) {
            NodeList cells = ((Element) rows.item(i)).getElementsByTagName("w:tc");
            for (int j = 0; j < cells.getLength(); j++) {
                sb.append(readCellText((Element) cells.item(j))).append(' ');
            }
        }
        return sb.toString();
    }

    private static String normalize(String s) {
        return s == null ? "" : s.replaceAll("[\\s\\u00a0\\u3000\\u000B]+", "");
    }

    private static List<Element> directChildren(Element parent, String tag) {
        List<Element> r = new ArrayList<Element>();
        NodeList cs = parent.getChildNodes();
        for (int i = 0; i < cs.getLength(); i++)
            if (tag.equals(cs.item(i).getNodeName())) r.add((Element) cs.item(i));
        return r;
    }

    private static List<Element> directChildrenByTag(Document doc, String tag) {
        List<Element> r = new ArrayList<Element>();
        NodeList cs = doc.getElementsByTagName(tag);
        for (int i = 0; i < cs.getLength(); i++) r.add((Element) cs.item(i));
        return r;
    }

    private static Element firstChild(Element parent, String tag) {
        if (parent == null) return null;
        NodeList cs = parent.getChildNodes();
        for (int i = 0; i < cs.getLength(); i++)
            if (tag.equals(cs.item(i).getNodeName())) return (Element) cs.item(i);
        return null;
    }

    private static byte[] readAll(InputStream in) throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int len;
        while ((len = in.read(buf)) > 0) bos.write(buf, 0, len);
        return bos.toByteArray();
    }

    private static void closeQuietly(Closeable c) {
        if (c != null) try { c.close(); } catch (Exception ignored) {}
    }
}
