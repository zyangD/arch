package com.arch.nancheng.service.impl;
import com.arch.nancheng.domain.relic.RelicBoneAppraisalVO;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import java.io.*;
import java.util.*;
import java.util.regex.Pattern;

/** 兽骨鉴定表 xlsx 读取器：按表头字母解析全部 122 列到 dataJson，核心列冗余独立。 */
public final class BoneAppraisalExcelReader {
    private static final Pattern NUM = Pattern.compile("^\\d+(\\.\\d+)?$");

    public static final class ParseResult {
        public final List<RelicBoneAppraisalVO> rows = new ArrayList<RelicBoneAppraisalVO>();
    }

    public static ParseResult parse(byte[] bytes) {
        ParseResult res = new ParseResult();
        XSSFWorkbook wb = null;
        try {
            wb = new XSSFWorkbook(new ByteArrayInputStream(bytes));
            Sheet sheet = wb.getSheetAt(0);
            int first = sheet.getFirstRowNum();
            Row hdr = sheet.getRow(first);
            // 列索引 -> 列字母
            Map<Integer,String> colLetter = new HashMap<Integer,String>();
            if (hdr != null) {
                for (Cell c : hdr) {
                    String letter = colName(c.getColumnIndex());
                    colLetter.put(c.getColumnIndex(), letter);
                }
            }
            int sort = 0;
            for (int r = first + 1; r <= sheet.getLastRowNum(); r++) {
                Row row = sheet.getRow(r);
                if (row == null) continue;
                // 判定数据行：A 列（遗址）非空
                Cell a = row.getCell(0);
                String site = cellStr(a);
                if (site.trim().isEmpty() || "遗址".equals(site.trim())) continue;
                Map<String,String> data = new LinkedHashMap<String,String>();
                for (Cell c : row) {
                    String letter = colLetter.get(c.getColumnIndex());
                    if (letter == null) letter = colName(c.getColumnIndex());
                    String val = cellStr(c);
                    if (!val.trim().isEmpty()) data.put(letter, val.trim());
                }
                RelicBoneAppraisalVO v = new RelicBoneAppraisalVO();
                v.setRowNo(r + 1);
                v.setSiteName(nvl(data.get("A")));
                v.setTrenchNo(nvl(data.get("B")));
                v.setUnitName(nvl(data.get("C")));
                v.setEraName(nvl(data.get("D")));
                v.setSpecies(nvl(data.get("E")));
                v.setBoneName(nvl(data.get("F")));
                v.setQuantity(parseDec(nvl(data.get("I"))));
                v.setWeightG(parseDec(nvl(data.get("S"))));
                v.setDataJson(SimpleJson.write(data));
                v.setSortNo(sort++);
                res.rows.add(v);
            }
        } catch (Exception e) {
            throw new IllegalArgumentException("读取兽骨鉴定表 xlsx 失败：" + e.getMessage(), e);
        } finally {
            if (wb != null) try { wb.close(); } catch (IOException ignored) {}
        }
        if (res.rows.isEmpty()) throw new IllegalArgumentException("未识别到兽骨数据行，请确认上传的是填写好的兽骨鉴定表");
        return res;
    }

    private static String cellStr(Cell c) {
        if (c == null) return "";
        switch (c.getCellType()) {
            case STRING: return c.getStringCellValue();
            case NUMERIC:
                if (DateUtil.isCellDateFormatted(c)) return String.valueOf(c.getDateCellValue());
                double d = c.getNumericCellValue();
                if (d == Math.rint(d) && Math.abs(d) < 1e15) return String.valueOf((long) d);
                return String.valueOf(d);
            case BOOLEAN: return String.valueOf(c.getBooleanCellValue());
            case FORMULA:
                try { return c.getStringCellValue(); } catch (Exception e) { return String.valueOf(c.getNumericCellValue()); }
            default: return "";
        }
    }
    private static java.math.BigDecimal parseDec(String s) {
        if (s==null||s.trim().isEmpty()) return java.math.BigDecimal.ZERO;
        String t=s.trim().replaceAll("[^0-9.\\-]","");
        if (t.isEmpty()||".".equals(t)) return java.math.BigDecimal.ZERO;
        try { return new java.math.BigDecimal(t); } catch (Exception e){ return java.math.BigDecimal.ZERO; }
    }
    private static String nvl(String s){ return s==null?"":s; }
    private static String colName(int idx) {
        StringBuilder b=new StringBuilder(); int n=idx+1;
        while(n>0){ int r=(n-1)%26; b.insert(0,(char)('A'+r)); n=(n-1)/26; }
        return b.toString();
    }
    private BoneAppraisalExcelReader(){}
}
