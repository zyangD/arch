package com.arch.nancheng.service.impl;

import org.apache.poi.hwpf.HWPFDocument;
import org.apache.poi.hwpf.usermodel.*;
import org.apache.poi.xwpf.usermodel.*;
import com.arch.nancheng.domain.relic.RelicArtifactVO;

import java.io.*;
import java.util.*;
import java.util.regex.Pattern;

/**
 * 出土器物登记表 Word 读取器（支持 .doc 老格式与 .docx 新格式）。
 *
 * <p>附件为「发掘出土器物登记表」：每个分页含一张 17 行表格：
 * 第 1 行元数据（遗迹编号/发掘地点/发掘者姓名/发掘日期）、
 * 第 2~3 行两级表头、第 4 行起为数据行（编号/类别/器物名称/数量/整/破/残/层次/时代/验收人/备注）。
 * 数据行按「编号列为数字或遗迹号前缀+数字（如 F4：1）」判定，跳过元数据行与表头行。</p>
 *
 * <p>用 Apache POI：HWPF 读 .doc，XWPF 读 .docx。两者都把每个表格的单元格文本
 * 统一抽取为 {@code List<List<String>>}（合并单元格由 POI 自动展开），再统一解析。</p>
 */
public final class ArtifactDocReader {

    /**
     * 编号兼容两种写法：
     *   ① 纯数字：1、15、100
     *   ② 遗迹号前缀 + 分隔符 + 数字：F4：1、F4:1、H398-12、房址F4 3
     * 统一取末尾数字作为 ITEM_NO（数据库字段为整数）。
     */
    private static final Pattern ITEM_NO = Pattern.compile("^(?:.*?[^0-9])?(\\d+)$");

    /** 解析结果：元数据 + 数据行 */
    public static final class ParseResult {
        public String location = "";
        public String excavator = "";
        public String excavDate = "";
        public final List<RelicArtifactVO> rows = new ArrayList<RelicArtifactVO>();
    }

    /** 从上传文件字节解析（按扩展名或内容自动识别 doc/docx） */
    public static ParseResult parse(byte[] bytes, String fileName) {
        List<List<List<String>>> tables;
        String lower = fileName == null ? "" : fileName.toLowerCase();
        if (lower.endsWith(".docx")) {
            tables = readDocx(bytes);
        } else if (lower.endsWith(".doc")) {
            tables = readDoc(bytes);
        } else {
            // 按内容嗅探：OLE2(.doc) 头为 D0 CF 11 E0；ZIP(.docx) 头为 PK
            if (bytes.length > 4 && (bytes[0] & 0xff) == 0xD0 && (bytes[1] & 0xff) == 0xCF) {
                tables = readDoc(bytes);
            } else {
                tables = readDocx(bytes);
            }
        }
        if (tables == null || tables.isEmpty()) {
            throw new IllegalArgumentException("文档中未找到任何表格，请上传填写好的出土器物登记表");
        }
        return extract(tables);
    }

    /** 读取 .doc（HWPF）的所有表格 */
    private static List<List<List<String>>> readDoc(byte[] bytes) {
        List<List<List<String>>> result = new ArrayList<List<List<String>>>();
        HWPFDocument doc = null;
        try {
            doc = new HWPFDocument(new ByteArrayInputStream(bytes));
            TableIterator it = new TableIterator(doc.getRange());
            while (it.hasNext()) {
                Table t = it.next();
                List<List<String>> table = new ArrayList<List<String>>();
                for (int r = 0; r < t.numRows(); r++) {
                    TableRow row = t.getRow(r);
                    List<String> cells = new ArrayList<String>();
                    for (int c = 0; c < row.numCells(); c++) {
                        cells.add(clean(row.getCell(c).text()));
                    }
                    table.add(cells);
                }
                result.add(table);
            }
        } catch (Exception e) {
            throw new IllegalArgumentException("读取 .doc 文档失败：" + e.getMessage(), e);
        } finally {
            if (doc != null) try { doc.close(); } catch (IOException ignored) {}
        }
        return result;
    }

    /** 读取 .docx（XWPF）的所有表格 */
    private static List<List<List<String>>> readDocx(byte[] bytes) {
        List<List<List<String>>> result = new ArrayList<List<List<String>>>();
        XWPFDocument doc = null;
        try {
            doc = new XWPFDocument(new ByteArrayInputStream(bytes));
            for (XWPFTable t : doc.getTables()) {
                List<List<String>> table = new ArrayList<List<String>>();
                for (XWPFTableRow row : t.getRows()) {
                    List<String> cells = new ArrayList<String>();
                    for (XWPFTableCell c : row.getTableCells()) {
                        cells.add(clean(c.getText()));
                    }
                    table.add(cells);
                }
                result.add(table);
            }
        } catch (Exception e) {
            throw new IllegalArgumentException("读取 .docx 文档失败：" + e.getMessage(), e);
        } finally {
            if (doc != null) try { doc.close(); } catch (IOException ignored) {}
        }
        return result;
    }

    /** 从所有表格抽取元数据与数据行 */
    private static ParseResult extract(List<List<List<String>>> tables) {
        ParseResult res = new ParseResult();
        int sort = 0;
        for (List<List<String>> table : tables) {
            for (int r = 0; r < table.size(); r++) {
                List<String> cells = table.get(r);
                if (cells.isEmpty()) continue;
                // 元数据行：首格为「遗迹编号」
                if (r == 0 && !cells.isEmpty() && "遗迹编号".equals(cells.get(0))) {
                    parseMeta(cells, res);
                    continue;
                }
                // 数据行：首格为编号（纯数字或「遗迹号：序号」）
                Integer itemNo = parseItemNo(cells.get(0));
                if (itemNo == null) continue;
                RelicArtifactVO v = new RelicArtifactVO();
                v.setItemNo(itemNo);
                v.setCategory(get(cells, 1));
                v.setItemName(get(cells, 2));
                v.setQuantity(parseInt(get(cells, 3)));
                v.setCondition(parseCondition(cells));
                v.setLayerName(get(cells, 7));
                v.setEra(get(cells, 8));
                v.setInspector(get(cells, 9));
                v.setRemark(get(cells, 10));
                v.setSortNo(sort++);
                res.rows.add(v);
            }
        }
        if (res.rows.isEmpty()) {
            throw new IllegalArgumentException("未识别到器物数据行，请确认上传的是填写好的出土器物登记表");
        }
        return res;
    }

    /** 解析元数据行：遗迹编号|H398|发掘地点|...|发掘者姓名|张孝阳|发掘日期|... */
    private static void parseMeta(List<String> cells, ParseResult res) {
        for (int i = 0; i + 1 < cells.size(); i++) {
            String k = cells.get(i).replace(" ", "").replace("\u3000", "");
            String v = cells.get(i + 1);
            if ("发掘地点".equals(k)) res.location = v;
            else if ("发掘者姓名".equals(k)) res.excavator = v;
            else if ("发掘日期".equals(k)) res.excavDate = v;
        }
    }

    /** 现状：整/破/残三列中打勾(√/✓/v)的那一列 */
    private static String parseCondition(List<String> cells) {
        String[] labels = {"整", "破", "残"};
        for (int i = 0; i < 3; i++) {
            String v = get(cells, 4 + i);
            if (isCheck(v)) return labels[i];
        }
        return "";
    }

    private static boolean isCheck(String v) {
        if (v == null) return false;
        String s = v.trim();
        return "√".equals(s) || "✓".equals(s) || "v".equalsIgnoreCase(s) || "对".equals(s) || "1".equals(s);
    }

    /** 解析编号：纯数字直接转换；「F4：1」等形式取末尾数字 */
    private static Integer parseItemNo(String s) {
        if (s == null) return null;
        String t = s.trim();
        if (t.isEmpty()) return null;
        java.util.regex.Matcher m = ITEM_NO.matcher(t);
        if (!m.matches()) return null;
        try {
            return Integer.valueOf(m.group(1));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String get(List<String> cells, int i) {
        return i >= 0 && i < cells.size() ? cells.get(i).trim() : "";
    }

    private static Integer parseInt(String s) {
        if (s == null || s.trim().isEmpty()) return 0;
        try {
            String t = s.trim();
            // 兼容 "1件" 这类带单位写法
            t = t.replaceAll("[^0-9]", "");
            return t.isEmpty() ? 0 : Integer.parseInt(t);
        } catch (NumberFormatException e) { return 0; }
    }

    private static String clean(String s) {
        if (s == null) return "";
        return s.replace("\r", "").replace("\n", "").replace("\u3000", " ").trim();
    }

    private ArtifactDocReader() {}
}
