package com.arch.nancheng.service.impl;

import com.arch.nancheng.domain.relic.RelicArtifactCardVO;
import org.apache.poi.xwpf.usermodel.*;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 器物卡片 docx 读取器。
 * 附件每张卡片是一张 12 行表格（标签-值成对出现），页眉段落含发掘年度/探方号。
 * 一个文档含 N 张卡片表格，解析为 N 条行式记录。
 */
public final class ArtifactCardDocxReader {

    public static final class ParseResult {
        public String excavYear = "";
        public String trenchNo = "";
        public final List<RelicArtifactCardVO> rows = new ArrayList<RelicArtifactCardVO>();
    }

    private static final Pattern YEAR = Pattern.compile("发掘年度[：:]\\s*([^\\s]+)");
    private static final Pattern TRENCH = Pattern.compile("探方号[：:]\\s*([^\\s]+)");

    public static ParseResult parse(byte[] bytes) {
        ParseResult res = new ParseResult();
        XWPFDocument doc = null;
        try {
            doc = new XWPFDocument(new ByteArrayInputStream(bytes));
            // 元数据从段落提取（每页重复，取首次非空）
            for (XWPFParagraph p : doc.getParagraphs()) {
                String t = p.getText();
                if (t == null) continue;
                if (res.excavYear.isEmpty()) {
                    Matcher m = YEAR.matcher(t);
                    if (m.find()) res.excavYear = m.group(1);
                }
                if (res.trenchNo.isEmpty()) {
                    Matcher m = TRENCH.matcher(t);
                    if (m.find()) res.trenchNo = m.group(1);
                }
            }
            // 每个表格 = 一张卡片
            int sort = 0;
            for (XWPFTable tbl : doc.getTables()) {
                RelicArtifactCardVO v = parseCard(tbl);
                if (v == null) continue;
                v.setExcavYear(res.excavYear);
                v.setTrenchNo(res.trenchNo);
                v.setSortNo(sort++);
                res.rows.add(v);
            }
        } catch (Exception e) {
            throw new IllegalArgumentException("读取器物卡片 docx 失败：" + e.getMessage(), e);
        } finally {
            if (doc != null) try { doc.close(); } catch (IOException ignored) {}
        }
        if (res.rows.isEmpty()) {
            throw new IllegalArgumentException("未识别到器物卡片，请确认上传的是填写好的器物卡片文档");
        }
        return res;
    }

    /** 解析一张卡片表格：把每行单元格按「标签-值」成对收集到 Map */
    private static RelicArtifactCardVO parseCard(XWPFTable tbl) {
        Map<String, String> kv = new LinkedHashMap<String, String>();
        // 忽略固定标签（无值字段）
        Set<String> ignore = new HashSet<String>(Arrays.asList("器物线图/照片"));
        for (XWPFTableRow row : tbl.getRows()) {
            List<String> cells = new ArrayList<String>();
            for (XWPFTableCell c : row.getTableCells()) {
                cells.add(nvl(c.getText()).trim());
            }
            // 相邻两两配对：标签 -> 值
            for (int i = 0; i + 1 < cells.size(); i += 2) {
                String key = cells.get(i);
                String val = cells.get(i + 1);
                if (key.isEmpty()) continue;
                if (ignore.contains(key)) continue;
                // 若值恰好又是下一个标签（如缺少值），跳过写入空
                kv.put(key, val);
            }
        }
        if (kv.isEmpty()) return null;
        RelicArtifactCardVO v = new RelicArtifactCardVO();
        v.setRegNo(get(kv, "登记号"));
        v.setItemName(get(kv, "器名"));
        v.setItemCode(get(kv, "器物号"));
        v.setRecorder(get(kv, "记录者"));
        v.setUnitName(get(kv, "出土单位"));
        v.setEraName(get(kv, "时代"));
        v.setMouthInnerD(get(kv, "口内径"));
        v.setMouthOuterD(get(kv, "口外径"));
        v.setBaseInnerD(get(kv, "底内径"));
        v.setBaseOuterD(get(kv, "底外径"));
        v.setMaxBellyD(get(kv, "最大腹径"));
        v.setMaxBellyH(get(kv, "最大腹径高"));
        v.setTotalHeight(get(kv, "通高"));
        v.setOtherSize(get(kv, "其他尺寸"));
        v.setPotteryType(get(kv, "陶质"));
        v.setDescription(get(kv, "器物描述"));
        v.setMakingTrace(get(kv, "制作痕迹"));
        v.setUseTrace(get(kv, "使用痕迹"));
        v.setOther(get(kv, "其他"));
        return v;
    }

    private static String get(Map<String, String> m, String k) {
        String v = m.get(k);
        return v == null ? "" : v;
    }
    private static String nvl(String s) { return s == null ? "" : s; }

    private ArtifactCardDocxReader() {}
}
