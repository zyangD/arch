package com.arch.nancheng.service.impl;

import com.arch.nancheng.domain.relic.*;
import org.apache.poi.xwpf.usermodel.*;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

/**
 * 瓦片/砖块统计表 Word(.docx) 导出生成器（POI XWPF 从零生成）
 * <p>输出两张表对应结构：
 * 瓦片(statType=1)：列 类型|纹饰|泥质红陶|泥质灰陶|合计|百分比；分组与行标签来自行清单；
 * 砖块(statType=2)：列 类型|残块数量|百分比。
 * 合计/百分比由数据实时计算，口径与网页一致（百分比=行值/总计）。</p>
 */
public final class BrickTileDocxBuilder {

    private BrickTileDocxBuilder() {}

    /** 一行数据模型 */
    public static class RowData {
        public final String groupName;
        public final String rowName;
        public final Map<Integer, BigDecimal> values = new LinkedHashMap<Integer, BigDecimal>();
        public RowData(String groupName, String rowName) {
            this.groupName = groupName; this.rowName = rowName;
        }
    }

    /** 文档头部信息 */
    public static class Meta {
        public String year = "", trenchCode = "", unitNo = "", recorder = "", date = "";
    }

    /**
     * @param statType 1=瓦片 2=砖块
     * @param rows     行数据（按行清单顺序）
     * @param clayTypes 列键：瓦片 [1,2]，砖块 [1]
     * @param clayNames 列名：瓦片 [泥质红陶,泥质灰陶]，砖块 [残块数量]
     */
    public static byte[] build(int statType, Meta meta, List<RowData> rows,
                               int[] clayTypes, String[] clayNames) {
        XWPFDocument doc = new XWPFDocument();
        // 标题
        XWPFParagraph title = doc.createParagraph();
        title.setAlignment(ParagraphAlignment.CENTER);
        XWPFRun r = title.createRun();
        r.setBold(true);
        r.setFontSize(14);
        r.setText(statType == 1 ? "南城遗址瓦片数量及器形统计表" : "南城遗址砖块数量及器形统计表");

        // 抬头
        XWPFParagraph info = doc.createParagraph();
        info.createRun().setText("发掘年度：" + meta.year + "    探方号：" + meta.trenchCode
                + "    单位号：" + meta.unitNo);

        int dataCols = clayTypes.length;
        // 瓦片：类型|纹饰|泥质红陶|泥质灰陶|合计|百分比；砖块：类型|残块数量|百分比
        int totalCols = (statType == 1) ? (2 + dataCols + 2) : (1 + 1 + 1);
        XWPFTable table = doc.createTable(Math.max(rows.size() + 3, 2), totalCols);

        // 表头
        XWPFTableRow header = table.getRow(0);
        if (statType == 1) {
            setCell(header, 0, "类型"); setCell(header, 1, "纹饰");
            for (int i = 0; i < dataCols; i++) setCell(header, 2 + i, clayNames[i]);
            setCell(header, 2 + dataCols, "合计（个）");
            setCell(header, 3 + dataCols, "百分比（%）");
        } else {
            setCell(header, 0, "类型"); setCell(header, 1, "残块数量（个）"); setCell(header, 2, "百分比（%）");
        }

        // 先算总计
        BigDecimal grand = BigDecimal.ZERO;
        for (RowData rd : rows) for (BigDecimal v : rd.values.values()) if (v != null) grand = grand.add(v);

        int rowIdx = 1;
        for (RowData rd : rows) {
            XWPFTableRow tr = table.getRow(rowIdx);
            if (tr == null) tr = table.createRow();
            BigDecimal rowTotal = BigDecimal.ZERO;
            if (statType == 1) {
                setCell(tr, 0, rd.groupName); setCell(tr, 1, rd.rowName);
                for (int i = 0; i < dataCols; i++) {
                    int key = clayTypes[i];
                    BigDecimal v = rd.values.get(key);
                    setCell(tr, 2 + i, fmt(v));
                    if (v != null) rowTotal = rowTotal.add(v);
                }
                setCell(tr, 2 + dataCols, fmt(rowTotal));
                setCell(tr, 3 + dataCols, pct(rowTotal, grand));
            } else {
                setCell(tr, 0, rd.rowName);
                BigDecimal v = rd.values.get(1);
                setCell(tr, 1, fmt(v));
                if (v != null) rowTotal = rowTotal.add(v);
                setCell(tr, 2, pct(rowTotal, grand));
            }
            rowIdx++;
        }

        // 合计行
        XWPFTableRow sumRow = table.getRow(rowIdx);
        if (sumRow == null) sumRow = table.createRow();
        if (statType == 1) {
            setCell(sumRow, 0, "合计"); setCell(sumRow, 1, "");
            for (int i = 0; i < dataCols; i++) {
                int key = clayTypes[i];
                BigDecimal colSum = BigDecimal.ZERO;
                for (RowData rd : rows) { BigDecimal v = rd.values.get(key); if (v != null) colSum = colSum.add(v); }
                setCell(sumRow, 2 + i, fmt(colSum));
            }
            setCell(sumRow, 2 + dataCols, fmt(grand));
            setCell(sumRow, 3 + dataCols, grand.compareTo(BigDecimal.ZERO) == 0 ? "" : "100%");
        } else {
            setCell(sumRow, 0, "合计"); setCell(sumRow, 1, fmt(grand));
            setCell(sumRow, 2, grand.compareTo(BigDecimal.ZERO) == 0 ? "" : "100%");
        }

        // 尾部
        XWPFParagraph tail = doc.createParagraph();
        tail.createRun().setText("统计人：" + meta.recorder + "        填表时间：" + meta.date);

        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        try { doc.write(bos); doc.close(); return bos.toByteArray(); }
        catch (Exception e) { throw new RuntimeException("生成统计表 Word 失败", e); }
    }

    private static void setCell(XWPFTableRow row, int idx, String text) {
        XWPFTableCell c = row.getCell(idx);
        if (c == null) return;
        c.setText(text == null ? "" : text);
    }

    private static String fmt(BigDecimal v) {
        if (v == null) return "";
        BigDecimal s = v.setScale(3, RoundingMode.HALF_UP).stripTrailingZeros();
        return s.scale() <= 0 ? s.toBigInteger().toString() : s.toPlainString();
    }

    private static String pct(BigDecimal part, BigDecimal total) {
        if (part == null || total == null || total.compareTo(BigDecimal.ZERO) == 0) return "";
        BigDecimal p = part.multiply(BigDecimal.valueOf(100)).divide(total, 2, RoundingMode.HALF_UP).stripTrailingZeros();
        return (p.scale() <= 0 ? p.toBigInteger().toString() : p.toPlainString()) + "%";
    }
}
