package com.arch.nancheng.service.impl;

import org.apache.poi.hwpf.HWPFDocument;
import org.apache.poi.hwpf.usermodel.Table;
import org.apache.poi.hwpf.usermodel.TableIterator;
import org.apache.poi.hwpf.usermodel.TableRow;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableCell;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 探方登记模块 Word(.doc/.docx) 读取器。
 *
 * <p>探方各登记项的批量导入以「参考模版」里的 Word 登记表为载体（每个登记项一份表）：
 * 出土陶瓷片/石块、出土小件、采集土样/植硅石、采集炭样、兽骨、人骨、绘图、摄影、RTK。
 * 本读取器把各类表格统一抽成 {@code List<List<String>>}（合并单元格由 POI 自动展开），
 * 再按各自的表头列位解析成结构化行。</p>
 *
 * <p>解析结果以「字段名 -> 值」的 Map 列表返回，字段名与各登记项的请求 VO 一致
 * （如 regCode/sampleUnit/sampleName/quantity/collector/...），
 * 前端可直接转成批量导入弹窗通用的 rows 结构。</p>
 */
public final class TrenchRegisterDocReader {

    /** 解析结果：结构化数据行 */
    public static final class ParseResult {
        /** 每行一个 Map，键为登记项 VO 字段名 */
        public final List<Map<String, Object>> rows = new ArrayList<Map<String, Object>>();
        /** 解析过程中的提示（如跳过的行数、类别过滤情况） */
        public final List<String> notes = new ArrayList<String>();
    }

    /** 从上传文件字节解析（按扩展名或内容自动识别 doc/docx） */
    public static ParseResult parse(byte[] bytes, String fileName, String template) {
        List<List<List<String>>> tables = readTables(bytes, fileName);
        if (tables == null || tables.isEmpty()) {
            throw new IllegalArgumentException("文档中未找到任何表格，请上传填写好的登记表");
        }
        ParseResult res = new ParseResult();
        String tpl = template == null ? "" : template.trim();
        if ("pottery".equals(tpl)) {
            parsePottery(tables, res);
        } else if ("smallfind".equals(tpl)) {
            parseSmallFind(tables, res);
        } else if ("sample".equals(tpl)) {
            parseSample(tables, res);
        } else if ("bone".equals(tpl)) {
            parseBone(tables, res);
        } else if ("drawing".equals(tpl)) {
            parseDrawing(tables, res);
        } else if ("photo".equals(tpl)) {
            parsePhoto(tables, res);
        } else if ("rtk".equals(tpl)) {
            parseRtk(tables, res);
        } else {
            throw new IllegalArgumentException("未知的登记表类型：" + tpl);
        }
        if (res.rows.isEmpty()) {
            throw new IllegalArgumentException("未在文档中识别到有效数据行，请确认上传的是填写好的登记表");
        }
        return res;
    }

    // ==================== 各模板解析 ====================

    /**
     * 出土陶瓷片、石块登记表：序号|编号|出土单位|名称|数量|采集者|日期|备注
     * <p>「名称」列区分 陶片 / 石块，两类同表共存，按类别分流到不同登记项。</p>
     */
    private static void parsePottery(List<List<List<String>>> tables, ParseResult res) {
        for (List<List<String>> table : tables) {
            for (int r = 1; r < table.size(); r++) {
                List<String> cells = table.get(r);
                String regCode = get(cells, 1);
                String sampleName = get(cells, 3);
                // 数据行判定：编号非空；名称为空视为模板空行
                if (regCode.isEmpty() || sampleName.isEmpty()) continue;
                Map<String, Object> row = new LinkedHashMap<String, Object>();
                row.put("regCode", regCode);
                row.put("sampleUnit", get(cells, 2));
                row.put("sampleName", sampleName);
                row.put("quantity", parseInt(get(cells, 4)));
                row.put("collector", get(cells, 5));
                putDate(row, "startDate", "endDate", get(cells, 6));
                row.put("remark", get(cells, 7));
                putSeqNo(row, cells);
                res.rows.add(row);
            }
        }
    }

    /**
     * 出土小件登记表（两级表头）：
     * 序号|出土编号|器物名称|质地|数量|RTK|坐标（米：西/南/深）|日期|备注
     */
    private static void parseSmallFind(List<List<List<String>>> tables, ParseResult res) {
        for (List<List<String>> table : tables) {
            for (int r = 1; r < table.size(); r++) {
                List<String> cells = table.get(r);
                String findCode = get(cells, 1);
                if (findCode.isEmpty()) continue;
                // 两级表头行：第 2 行是坐标的子表头（西/南/深），跳过
                if ("西".equals(get(cells, 6)) || "南".equals(get(cells, 7)) || "深".equals(get(cells, 8))) continue;
                Map<String, Object> row = new LinkedHashMap<String, Object>();
                row.put("findCode", findCode);
                row.put("artifactName", get(cells, 2));
                // 质地：仅石/骨/陶/铜/铁/砖/瓦/蚌/角/牙 可入库；其余（如「绿松石」）记录原文，
                //   由前端提示用户「质地不在可选范围」，该行不导入
                String texRaw = get(cells, 3);
                Object texCode = textureCode(texRaw);
                row.put("texture", texCode);
                if (!texRaw.isEmpty() && texCode == null) {
                    row.put("textureInvalid", texRaw);
                }
                row.put("quantity", parseInt(get(cells, 4)));
                row.put("rtkCode", get(cells, 5));
                row.put("coordWest", get(cells, 6));
                row.put("coordSouth", get(cells, 7));
                row.put("coordDepth", get(cells, 8));
                row.put("recordDate", parseDate(get(cells, 9)));
                row.put("remark", get(cells, 10));
                putSeqNo(row, cells);
                res.rows.add(row);
            }
        }
    }

    /**
     * 采集土样、植硅石 / 采集炭样登记表：
     * 序号|编号|取样单位（位置）|样本名称|数量|采集者|日期|备注
     * <p>「样本名称」区分 土样(浮选土样) / 植硅石 / 炭样，同表共存时按类别分流。</p>
     */
    private static void parseSample(List<List<List<String>>> tables, ParseResult res) {
        for (List<List<String>> table : tables) {
            for (int r = 1; r < table.size(); r++) {
                List<String> cells = table.get(r);
                String regCode = get(cells, 1);
                String sampleName = get(cells, 3);
                if (regCode.isEmpty() || sampleName.isEmpty()) continue;
                Map<String, Object> row = new LinkedHashMap<String, Object>();
                row.put("regCode", regCode);
                row.put("sampleUnit", get(cells, 2));
                row.put("sampleName", sampleName);
                row.put("quantity", parseInt(get(cells, 4)));
                row.put("collector", get(cells, 5));
                putDate(row, "startDate", "endDate", get(cells, 6));
                row.put("remark", get(cells, 7));
                putSeqNo(row, cells);
                res.rows.add(row);
            }
        }
    }

    /**
     * 兽骨 / 人骨登记表：序号|编号|取样单位（位置）|数量|采集者|日期|备注
     */
    private static void parseBone(List<List<List<String>>> tables, ParseResult res) {
        for (List<List<String>> table : tables) {
            for (int r = 1; r < table.size(); r++) {
                List<String> cells = table.get(r);
                String regCode = get(cells, 1);
                if (regCode.isEmpty()) continue;
                Map<String, Object> row = new LinkedHashMap<String, Object>();
                row.put("regCode", regCode);
                row.put("sampleUnit", get(cells, 2));
                row.put("quantity", parseInt(get(cells, 3)));
                row.put("collector", get(cells, 4));
                putDate(row, "startDate", "endDate", get(cells, 5));
                row.put("remark", get(cells, 6));
                putSeqNo(row, cells);
                res.rows.add(row);
            }
        }
    }

    /**
     * 绘图登记表(.docx)：序号|绘图号|图名|比例|绘图时间|绘图方式|绘图人|备注
     */
    private static void parseDrawing(List<List<List<String>>> tables, ParseResult res) {
        for (List<List<String>> table : tables) {
            for (int r = 1; r < table.size(); r++) {
                List<String> cells = table.get(r);
                String drawingCode = get(cells, 1);
                if (drawingCode.isEmpty()) continue;
                Map<String, Object> row = new LinkedHashMap<String, Object>();
                row.put("drawingCode", drawingCode);
                row.put("drawingName", get(cells, 2));
                row.put("scale", get(cells, 3));
                row.put("drawingTime", parseDateTime(get(cells, 4)));
                row.put("drawingMethod", get(cells, 5));
                row.put("draftsman", get(cells, 6));
                row.put("remark", get(cells, 7));
                putSeqNo(row, cells);
                res.rows.add(row);
            }
        }
    }

    /**
     * 摄影登记表：序号|拍摄内容|相机类型|摄影号|拍摄方向|天气|时间|拍摄者|备注
     */
    private static void parsePhoto(List<List<List<String>>> tables, ParseResult res) {
        for (List<List<String>> table : tables) {
            for (int r = 1; r < table.size(); r++) {
                List<String> cells = table.get(r);
                String photoCode = get(cells, 3);
                if (photoCode.isEmpty()) continue;
                Map<String, Object> row = new LinkedHashMap<String, Object>();
                row.put("photoContent", get(cells, 1));
                row.put("cameraType", get(cells, 2));
                row.put("photoCode", photoCode);
                row.put("photoDir", get(cells, 4));
                row.put("weather", get(cells, 5));
                row.put("shootTime", parseDateTime(get(cells, 6)));
                row.put("photographer", get(cells, 7));
                row.put("remark", get(cells, 8));
                putSeqNo(row, cells);
                res.rows.add(row);
            }
        }
    }

    /**
     * RTK 记录表。兼容两种版式：
     * <ol>
     *   <li>系统导出版（无序号列）：遗迹号/小件号|开口层位|坐标|名称|时间</li>
     *   <li>资料参考模版版（带序号列）：序号|遗迹号/小件号|开口层位|坐标|名称/是否修改点位信息/二次打点/补充点位|时间</li>
     * </ol>
     * ★ 通过表头首列是否为「序号」自动判别：带序号列时各数据列右移一位，
     *   并把文件序号写入 seqNo（所见即所存）；无序号列时维持旧行为（seqNo=null）。
     */
    private static void parseRtk(List<List<List<String>>> tables, ParseResult res) {
        for (List<List<String>> table : tables) {
            // 表头探测：首行首列为「序号」即带序号列的 6 列版式
            boolean hasSeqCol = false;
            if (!table.isEmpty()) {
                String head0 = get(table.get(0), 0);
                if (head0.replace(" ", "").replace("\u3000", "").equals("序号")) {
                    hasSeqCol = true;
                }
            }
            int off = hasSeqCol ? 1 : 0;
            for (int r = 1; r < table.size(); r++) {
                List<String> cells = table.get(r);
                String relatedCode = get(cells, off);
                if (relatedCode.isEmpty()) continue;
                Map<String, Object> row = new LinkedHashMap<String, Object>();
                row.put("relatedCode", relatedCode);
                row.put("openLayer", get(cells, off + 1));
                row.put("coord", get(cells, off + 2));
                row.put("pointName", get(cells, off + 3));
                row.put("recordTime", parseDateTime(get(cells, off + 4)));
                row.put("remark", "");
                // 带序号列时取文件「序号」（所见即所存），无序号列时保持 null
                if (hasSeqCol) {
                    putSeqNo(row, cells);
                } else {
                    row.put("seqNo", null);
                }
                res.rows.add(row);
            }
        }
    }

    // ==================== 字段工具 ====================

    /**
     * 序号：取表格第 1 列（表头「序号」列）的值。
     * <p>文档里没填序号（或填了非数字）时不写入 seqNo，由调用方处理；
     * 本方法不做任何自动编号，保证「所见即所存」——导什么序，库里就是什么序。</p>
     *
     * @param row   待写入的行
     * @param cells 该行单元格（cells[0] 即表头「序号」列）
     */
    private static void putSeqNo(Map<String, Object> row, List<String> cells) {
        String t = get(cells, 0);
        if (t.isEmpty()) return;
        try {
            row.put("seqNo", Integer.valueOf(Integer.parseInt(t.trim())));
        } catch (NumberFormatException e) {
            // 非数字序号（如「1-2」「（1）」）：不写入，交由上层按空序号处理
        }
    }

    /** 质地中文 -> code（与前端 textureLabels 一一对应：0石 1骨 2陶 3铜 4铁 5砖 6瓦 7蚌 8角 9牙）。
     * <p>TEXTURE 列为 tinyint，只能存数字，故未收录的质地不能原样透传
     * （会导致请求体反序列化失败）；未收录时返回 null，
     * 由调用方记录原文（textureInvalid）交前端提示「质地不在可选范围」，该行不导入。</p>
     */
    private static Object textureCode(String s) {
        String t = s == null ? "" : s.trim();
        if (t.isEmpty()) return null;
        if ("石".equals(t)) return Integer.valueOf(0);
        if ("骨".equals(t)) return Integer.valueOf(1);
        if ("陶".equals(t)) return Integer.valueOf(2);
        if ("铜".equals(t)) return Integer.valueOf(3);
        if ("铁".equals(t)) return Integer.valueOf(4);
        if ("砖".equals(t)) return Integer.valueOf(5);
        if ("瓦".equals(t)) return Integer.valueOf(6);
        if ("蚌".equals(t)) return Integer.valueOf(7);
        if ("角".equals(t)) return Integer.valueOf(8);
        if ("牙".equals(t)) return Integer.valueOf(9);
        // 未收录的质地：留空（tinyint 无法承载文本），交由上层提示用户
        return null;
    }

    /** 日期列：可能是「2026.9.8」单日或「2026.9.8-9.9」区间 */
    private static void putDate(Map<String, Object> row, String startKey, String endKey, String s) {
        String t = s == null ? "" : s.trim();
        if (t.isEmpty()) return;
        // 区间：以 - ~ 至 分隔；注意 "-" 也可能出现在负数或"F4：1"里，此处只按分隔符位置粗切
        int idx = -1;
        for (int i = 0; i < t.length(); i++) {
            char c = t.charAt(i);
            if (c == '-' || c == '~' || c == '—' || c == '至') { idx = i; break; }
        }
        if (idx > 0) {
            String a = t.substring(0, idx).trim();
            String b = t.substring(idx + 1).trim();
            String start = parseDate(a);
            String end = parseDate(b);
            // 区间右端若省略年份（如 2026.9.8-9.9 的 "9.9"），补齐为同年起
            if (start != null && end == null) {
                String guess = start.substring(0, 4) + "." + b;
                end = parseDate(guess);
            }
            if (start != null) row.put(startKey, start);
            if (end != null) row.put(endKey, end);
            return;
        }
        String d = parseDate(t);
        if (d != null) row.put(startKey, d);
    }

    /** 解析日期：支持 2026.9.8 / 2026-09-08 / 2026年9月8日 / 2026.9 */
    private static String parseDate(String s) {
        String t = s == null ? "" : s.trim()
                .replace("年", ".").replace("月", ".").replace("日", "")
                .replace("/", ".").replace("-", ".").replace("\u3000", "").trim();
        if (t.isEmpty()) return null;
        String[] p = t.split("\\.");
        try {
            if (p.length >= 3) {
                int y = Integer.parseInt(p[0].trim());
                int m = Integer.parseInt(p[1].trim());
                int d = Integer.parseInt(p[2].trim());
                return fmt(y, m, d);
            }
            if (p.length == 2) {
                int y = Integer.parseInt(p[0].trim());
                int m = Integer.parseInt(p[1].trim());
                return fmt(y, m, 1);
            }
        } catch (NumberFormatException e) {
            return null;
        }
        return null;
    }

    /** 解析日期时间（绘图/摄影/RTK 用），值形如 2026.9.19 */
    private static String parseDateTime(String s) {
        return parseDate(s);
    }

    private static String fmt(int y, int m, int d) {
        if (y < 1900 || y > 2200 || m < 1 || m > 12 || d < 1 || d > 31) return null;
        StringBuilder sb = new StringBuilder();
        sb.append(y).append('-');
        if (m < 10) sb.append('0');
        sb.append(m).append('-');
        if (d < 10) sb.append('0');
        sb.append(d);
        return sb.toString();
    }

    private static Integer parseInt(String s) {
        if (s == null) return null;
        String t = s.trim();
        if (t.isEmpty()) return null;
        t = t.replaceAll("[^0-9]", "");
        if (t.isEmpty()) return Integer.valueOf(0);
        try {
            return Integer.valueOf(t);
        } catch (NumberFormatException e) {
            return Integer.valueOf(0);
        }
    }

    private static String get(List<String> cells, int i) {
        if (cells == null || i < 0 || i >= cells.size()) return "";
        String s = cells.get(i);
        return s == null ? "" : s.trim();
    }

    // ==================== 文档读取 ====================

    private static List<List<List<String>>> readTables(byte[] bytes, String fileName) {
        String lower = fileName == null ? "" : fileName.toLowerCase();
        if (lower.endsWith(".docx")) {
            return readDocx(bytes);
        }
        if (lower.endsWith(".doc")) {
            return readDoc(bytes);
        }
        // 按内容嗅探：OLE2(.doc) 头为 D0 CF 11 E0；ZIP(.docx) 头为 PK
        if (bytes.length > 4 && (bytes[0] & 0xff) == 0xD0 && (bytes[1] & 0xff) == 0xCF) {
            return readDoc(bytes);
        }
        return readDocx(bytes);
    }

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

    private static String clean(String s) {
        if (s == null) return "";
        return s.replace("\r", "").replace("\n", "").replace("\u3000", " ").trim();
    }

    private TrenchRegisterDocReader() {}
}
