package com.arch.nancheng.service.impl;

import org.apache.poi.xwpf.usermodel.*;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.*;

import java.io.ByteArrayOutputStream;
import java.math.BigInteger;
import java.util.List;

/**
 * 探方登记项 Word(.docx) 登记表生成器。
 *
 * <p>与导入解析器 {@link TrenchRegisterDocReader} 完全对称：头行（表头）与数据行的
 * 列顺序、列数由调用方按各模板约定给出，保证「导出的文档与导入的文档格式一致、
 * 可直接再次导入」。</p>
 *
 * <p>版式：A4 横向；标题宋体 16pt 加粗居中；一张带单线边框的表格，表头加粗居中，
 * 单元格垂直居中、水平居中，正文宋体 10.5pt。使用 POI XWPF 生成标准 docx。</p>
 */
public final class TrenchRegisterDocxBuilder {

    private static final String FONT = "宋体";
    private static final double SZ_TITLE = 16;
    private static final double SZ_BODY = 10.5;
    /** 表级边框 0.75pt（OOXML w:sz = 6） */
    private static final int BORDER = 6;

    /**
     * 生成登记表 docx 字节。
     *
     * @param title   表格标题（如「陶片登记表」）
     * @param headers 表头列（决定列数与顺序，须与导入模板一致）
     * @param rows    数据行，每行长度应与 headers 一致（不足补空、超出截断）
     */
    public static byte[] build(String title, List<String> headers, List<List<String>> rows) {
        XWPFDocument doc = new XWPFDocument();
        try {
            setLandscapeA4(doc);

            XWPFParagraph titleP = doc.createParagraph();
            titleP.setAlignment(ParagraphAlignment.CENTER);
            XWPFRun titleRun = titleP.createRun();
            titleRun.setText(title == null ? "" : title);
            applyFont(titleRun, FONT, SZ_TITLE, true);

            int cols = headers == null ? 0 : headers.size();
            int dataRows = rows == null ? 0 : rows.size();
            XWPFTable table = doc.createTable(dataRows + 1, Math.max(cols, 1));
            setTableProps(table);

            // 表头行
            XWPFTableRow headRow = table.getRow(0);
            for (int c = 0; c < cols; c++) {
                setCell(headRow.getCell(c), headers.get(c), true);
            }
            // 数据行
            for (int r = 0; r < dataRows; r++) {
                XWPFTableRow row = table.getRow(r + 1);
                List<String> cells = rows.get(r);
                for (int c = 0; c < cols; c++) {
                    String v = (cells != null && c < cells.size()) ? cells.get(c) : "";
                    setCell(row.getCell(c), v, false);
                }
            }

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            doc.write(out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("生成 Word 登记表失败：" + e.getMessage(), e);
        } finally {
            try { doc.close(); } catch (Exception ignored) {}
        }
    }

    /** 单元格写值 + 居中 + 字体 */
    private static void setCell(XWPFTableCell cell, String text, boolean bold) {
        cell.setText(text == null ? "" : text);
        cell.setVerticalAlignment(XWPFTableCell.XWPFVertAlign.CENTER);
        for (XWPFParagraph p : cell.getParagraphs()) {
            p.setAlignment(ParagraphAlignment.CENTER);
            for (XWPFRun r : p.getRuns()) {
                applyFont(r, FONT, SZ_BODY, bold);
            }
        }
    }

    /** 表格属性：居中、表级单线边框 */
    private static void setTableProps(XWPFTable table) {
        CTTblPr pr = table.getCTTbl().getTblPr();
        if (pr == null) pr = table.getCTTbl().addNewTblPr();
        if (pr.isSetJc()) pr.getJc().setVal(STJcTable.CENTER);
        else pr.addNewJc().setVal(STJcTable.CENTER);
        CTTblBorders borders = pr.isSetTblBorders() ? pr.getTblBorders() : pr.addNewTblBorders();
        setBorder(borders, "top");
        setBorder(borders, "left");
        setBorder(borders, "bottom");
        setBorder(borders, "right");
        setBorder(borders, "insideH");
        setBorder(borders, "insideV");
    }

    private static void setBorder(CTTblBorders borders, String name) {
        CTBorder b;
        if ("top".equals(name)) b = borders.isSetTop() ? borders.getTop() : borders.addNewTop();
        else if ("left".equals(name)) b = borders.isSetLeft() ? borders.getLeft() : borders.addNewLeft();
        else if ("bottom".equals(name)) b = borders.isSetBottom() ? borders.getBottom() : borders.addNewBottom();
        else if ("right".equals(name)) b = borders.isSetRight() ? borders.getRight() : borders.addNewRight();
        else if ("insideH".equals(name)) b = borders.isSetInsideH() ? borders.getInsideH() : borders.addNewInsideH();
        else b = borders.isSetInsideV() ? borders.getInsideV() : borders.addNewInsideV();
        b.setVal(STBorder.SINGLE);
        b.setSz(BigInteger.valueOf(BORDER));
        b.setSpace(BigInteger.ZERO);
        b.setColor("auto");
    }

    /** 字体：中文宋体 + 字号 + 加粗 */
    private static void applyFont(XWPFRun r, String font, double size, boolean bold) {
        r.setFontFamily(font);
        r.setFontSize(size);
        if (bold) r.setBold(true);
        CTRPr rPr = r.getCTR().isSetRPr() ? r.getCTR().getRPr() : r.getCTR().addNewRPr();
        CTFonts fonts = rPr.sizeOfRFontsArray() > 0 ? rPr.getRFontsArray(0) : rPr.addNewRFonts();
        fonts.setEastAsia(font);
        fonts.setHint(STHint.EAST_ASIA);
    }

    /** 页面设置：A4 横向 */
    private static void setLandscapeA4(XWPFDocument doc) {
        CTDocument1 d = doc.getDocument();
        CTBody body = d.getBody();
        CTSectPr sect = body.isSetSectPr() ? body.getSectPr() : body.addNewSectPr();
        CTPageSz pgsz = sect.isSetPgSz() ? sect.getPgSz() : sect.addNewPgSz();
        pgsz.setW(BigInteger.valueOf(16838));
        pgsz.setH(BigInteger.valueOf(11906));
        pgsz.setOrient(STPageOrientation.LANDSCAPE);
        CTPageMar mar = sect.isSetPgMar() ? sect.getPgMar() : sect.addNewPgMar();
        mar.setTop(BigInteger.valueOf(1200));
        mar.setBottom(BigInteger.valueOf(1200));
        mar.setLeft(BigInteger.valueOf(1200));
        mar.setRight(BigInteger.valueOf(1200));
    }

    private TrenchRegisterDocxBuilder() {}
}
