package com.arch.nancheng.service.ai;

import com.arch.nancheng.domain.ai.AiExportReq;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.ByteArrayOutputStream;
import java.util.*;

/**
 * 自然语言查库结果 Excel 生成器。
 * <p>把前端回传的列名与数据行写成标准 xlsx：首行表头（加粗居中、冻结）、
 * 数值列写为数字、其余写文本，中文不乱码。</p>
 */
public final class AiExcelBuilder {

    private AiExcelBuilder() {}

    /** 最多导出行数，防止超大结果撑爆内存 */
    private static final int MAX_ROWS = 5000;

    public static byte[] build(AiExportReq req) {
        XSSFWorkbook wb = new XSSFWorkbook();
        try {
            Sheet sheet = wb.createSheet("查询结果");
            List<String> cols = req.getColumns() == null
                    ? Collections.<String>emptyList() : req.getColumns();
            List<String> labels = req.getColumnLabels() == null
                    ? Collections.<String>emptyList() : req.getColumnLabels();
            List<Map<String, Object>> rows = req.getRows() == null
                    ? Collections.<Map<String, Object>>emptyList() : req.getRows();
            if (rows.size() > MAX_ROWS) {
                rows = rows.subList(0, MAX_ROWS);
            }

            // 表头样式
            CellStyle hs = wb.createCellStyle();
            hs.setAlignment(HorizontalAlignment.CENTER);
            hs.setVerticalAlignment(VerticalAlignment.CENTER);
            Font hf = wb.createFont();
            hf.setBold(true);
            hs.setFont(hf);
            hs.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
            hs.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            Row hrow = sheet.createRow(0);
            for (int c = 0; c < cols.size(); c++) {
                Cell cell = hrow.createCell(c);
                // 表头优先显示中文名，取值仍按英文列名（cols）读取
                String label = c < labels.size() ? labels.get(c) : null;
                String headText = (label == null || label.trim().isEmpty()) ? cols.get(c) : label;
                cell.setCellValue(nullToEmpty(headText));
                cell.setCellStyle(hs);
                // 中文按更宽字符估算，列宽自适应并限制上下限
                int w = 8;
                for (int k = 0; k < headText.length(); k++) {
                    w += headText.charAt(k) > 255 ? 3 : 2;
                }
                sheet.setColumnWidth(c, Math.min(Math.max(w, 10), 60) * 256);
            }
            sheet.createFreezePane(0, 1);

            for (int r = 0; r < rows.size(); r++) {
                Map<String, Object> rowMap = rows.get(r);
                Row row = sheet.createRow(r + 1);
                for (int c = 0; c < cols.size(); c++) {
                    String key = cols.get(c);
                    Object v = rowMap == null ? null : rowMap.get(key);
                    Cell cell = row.createCell(c);
                    writeValue(cell, v);
                }
            }

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            wb.write(out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("生成 Excel 失败: " + e.getMessage(), e);
        } finally {
            try { wb.close(); } catch (Exception ignore) { }
        }
    }

    private static void writeValue(Cell cell, Object v) {
        if (v == null) {
            cell.setCellValue("");
        } else if (v instanceof Number) {
            cell.setCellValue(((Number) v).doubleValue());
        } else if (v instanceof Boolean) {
            cell.setCellValue((Boolean) v);
        } else if (v instanceof java.util.Date) {
            cell.setCellValue((java.util.Date) v);
        } else {
            String s = String.valueOf(v);
            // 纯数字字符串写成数值，便于 Excel 排序统计
            String t = s.trim();
            if (!t.isEmpty() && t.matches("^-?\\d+(\\.\\d+)?$")) {
                try {
                    cell.setCellValue(Double.parseDouble(t));
                } catch (NumberFormatException e) {
                    cell.setCellValue(s);
                }
            } else {
                cell.setCellValue(s);
            }
        }
    }

    private static String nullToEmpty(String s) {
        return s == null ? "" : s;
    }
}
