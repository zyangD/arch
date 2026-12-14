package com.arch.nancheng.service.impl;
import com.arch.nancheng.domain.relic.RelicBoneAppraisalVO;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import java.io.*;
import java.util.*;

/** 兽骨鉴定表 xlsx 生成器：按附件 122 列表头顺序回填 dataJson，格式与附件一致。 */
public final class BoneAppraisalExcelBuilder {
    public static final class DocData {
        public List<RelicBoneAppraisalVO> rows;
    }

    public static byte[] build(DocData data) {
        XSSFWorkbook wb = new XSSFWorkbook();
        try {
            Sheet sheet = wb.createSheet("Sheet1");
            List<BoneAppraisalHeaders.Header> headers = BoneAppraisalHeaders.all();
            // 表头样式
            CellStyle hs = wb.createCellStyle();
            hs.setAlignment(HorizontalAlignment.CENTER);
            Font hf = wb.createFont(); hf.setBold(true); hf.setFontHeightInPoints((short)10); hs.setFont(hf);
            Row hrow = sheet.createRow(0);
            for (int c=0;c<headers.size();c++) {
                Cell cell = hrow.createCell(c);
                cell.setCellValue(headers.get(c).label);
                cell.setCellStyle(hs);
                sheet.setColumnWidth(c, 3200);
            }
            List<RelicBoneAppraisalVO> rows = data.rows==null?Collections.<RelicBoneAppraisalVO>emptyList():data.rows;
            int r = 1;
            for (RelicBoneAppraisalVO v : rows) {
                Map<String,String> m = SimpleJson.read(v.getDataJson());
                Row row = sheet.createRow(r++);
                for (int c=0;c<headers.size();c++) {
                    String key = headers.get(c).key;
                    String val = m.get(key);
                    if (val==null||val.trim().isEmpty()) {
                        // 核心列兜底
                        if ("A".equals(key)) val=v.getSiteName();
                        else if ("B".equals(key)) val=v.getTrenchNo();
                        else if ("C".equals(key)) val=v.getUnitName();
                        else if ("D".equals(key)) val=v.getEraName();
                        else if ("E".equals(key)) val=v.getSpecies();
                        else if ("F".equals(key)) val=v.getBoneName();
                        else if ("I".equals(key)) val = v.getQuantity()==null?null:numStr(v.getQuantity());
                        else if ("S".equals(key)) val = v.getWeightG()==null?null:numStr(v.getWeightG());
                    }
                    if (val!=null && !val.trim().isEmpty()) {
                        Cell cell = row.createCell(c);
                        // 纯数字写数值型，否则文本
                        String t=val.trim();
                        if (t.matches("^-?\\d+(\\.\\d+)?$")) {
                            try { cell.setCellValue(Double.parseDouble(t)); } catch (Exception e){ cell.setCellValue(val); }
                        } else cell.setCellValue(val);
                    }
                }
            }
            ByteArrayOutputStream out=new ByteArrayOutputStream();
            wb.write(out); return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("生成兽骨鉴定表 xlsx 失败："+e.getMessage(),e);
        } finally { try { wb.close(); } catch (IOException ignored) {} }
    }
    private static String numStr(java.math.BigDecimal d) {
        String s=d.stripTrailingZeros().toPlainString();
        return s;
    }
    private BoneAppraisalExcelBuilder(){}
}
