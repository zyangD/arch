package com.arch.nancheng.service.impl;

import com.arch.nancheng.domain.trench.TrenchArtifactVO;
import org.apache.poi.xwpf.usermodel.*;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.*;

import java.io.ByteArrayOutputStream;
import java.math.BigInteger;
import java.util.Collections;
import java.util.List;

/**
 * 出土器物登记表 Word(.docx) 生成器。
 *
 * <p>版式完全对齐参考附件（郑州大学考古学系《发掘出土器物登记表》）。
 * 规范由 J7 / L1 两份 .docx 附件反解得到，并与 .doc 附件（F4 / H398 / H417）交叉校验一致：</p>
 * <ul>
 *   <li>页面：A4 横向（16838×11906 twips），页边距 上 1800 / 下 1800 / 左 1440 / 右 1440 twips</li>
 *   <li>标题：「郑州大学考古学系」「发掘出土器物登记表」宋体 24pt 加粗居中，字间距 80</li>
 *   <li>页码：「第  N  页」宋体 10.5pt 右对齐，右缩进 210 twips</li>
 *   <li>表格：16 列固定网格，每页一张 17 行表（1 元数据行 + 2 两级表头 + 14 数据行）</li>
 *   <li>行高：元数据 724 / 表头 347、384 / 数据 414 twips</li>
 *   <li>边框：表级单线 0.75pt(sz=6)，外框 1.5pt(sz=12)，个别分隔线 0.5pt(sz=4)</li>
 *   <li>字号：正文 宋体 10.5pt(sz=21)，单元格垂直居中</li>
 * </ul>
 *
 * <p>合并单元格用底层 XML gridSpan(横向) 与 vMerge(纵向) 实现，与附件一致。</p>
 */
public final class TrenchArtifactDocxBuilder {

    /** 每页数据行数（与附件一致） */
    public static final int ROWS_PER_PAGE = 14;

    /** 表格网格列宽（twips），16 列，合计 13591 */
    private static final int[] GRID = {
            693, 642, 2222, 1166, 800, 722, 430, 430, 241, 189, 677, 667, 467, 1055, 1222, 1968
    };

    /** 行高（twips） */
    private static final int H_META = 724;
    private static final int H_HEAD1 = 347;
    private static final int H_HEAD2 = 384;
    private static final int H_DATA = 414;

    /** 边框粗细（OOXML w:sz，单位 1/8 磅） */
    private static final int B_OUTER = 12;   // 1.5pt 外框
    private static final int B_INNER = 6;    // 0.75pt 常规线
    private static final int B_THIN = 4;     // 0.5pt 细分隔线

    /** 字号（磅） */
    private static final double SZ_TITLE = 24;    // 标题
    private static final double SZ_BODY = 10.5;   // 正文（五号）

    /** 字体 */
    private static final String FONT = "宋体";

    /** 纵向合并类型 */
    private static final int VM_NONE = 0;
    private static final int VM_RESTART = 1;
    private static final int VM_CONTINUE = 2;

    /** 文档数据 */
    public static final class DocData {
        public String trenchCode = "";
        public String location = "";
        public String excavator = "";
        public String excavDate = "";
        public List<TrenchArtifactVO> rows;
    }

    /** 单个逻辑单元格描述 */
    private static final class CellSpec {
        final int span;
        final String text;
        final int vMerge;
        final int top, left, bottom, right;
        final int spacing;

        CellSpec(int span, String text, int vMerge, int top, int left, int bottom, int right, int spacing) {
            this.span = span;
            this.text = text;
            this.vMerge = vMerge;
            this.top = top;
            this.left = left;
            this.bottom = bottom;
            this.right = right;
            this.spacing = spacing;
        }

        static CellSpec plain(int span, String text) {
            return new CellSpec(span, text, VM_NONE, 0, 0, 0, 0, 0);
        }
    }

    public static byte[] build(DocData data) {
        XWPFDocument doc = new XWPFDocument();
        try {
            setLandscapeA4(doc);

            List<TrenchArtifactVO> rows = data.rows == null
                    ? Collections.<TrenchArtifactVO>emptyList() : data.rows;
            int total = rows.size();
            int pages = Math.max(1, (total + ROWS_PER_PAGE - 1) / ROWS_PER_PAGE);

            for (int p = 0; p < pages; p++) {
                addTitle(doc, "郑州大学考古学系");
                addTitle(doc, "发掘出土器物登记表");
                addPageNo(doc, p + 1);

                int from = p * ROWS_PER_PAGE;
                int to = Math.min(from + ROWS_PER_PAGE, total);

                XWPFTable table = doc.createTable(3 + ROWS_PER_PAGE, GRID.length);
                setTableProps(table);

                // 第 0 行：元数据行
                buildRow(table, 0, metaRowSpecs(data), H_META);
                // 第 1、2 行：两级表头
                buildRow(table, 1, head1RowSpecs(), H_HEAD1);
                buildRow(table, 2, head2RowSpecs(), H_HEAD2);
                // 数据行
                for (int i = 0; i < ROWS_PER_PAGE; i++) {
                    int idx = from + i;
                    TrenchArtifactVO v = idx < to ? rows.get(idx) : null;
                    buildRow(table, 3 + i, dataRowSpecs(v), H_DATA);
                }

                // 分页符（最后一页不加）
                if (p < pages - 1) {
                    XWPFParagraph br = doc.createParagraph();
                    br.createRun().addBreak(BreakType.PAGE);
                }
            }

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            doc.write(out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("生成出土器物登记表 Word 失败：" + e.getMessage(), e);
        } finally {
            try { doc.close(); } catch (Exception ignored) {}
        }
    }

    /* ==================== 各行单元格定义 ==================== */

    /** 元数据行：遗迹编号|值|发掘地点|值|发掘者姓名|值|发掘日期|值 */
    private static CellSpec[] metaRowSpecs(DocData d) {
        return new CellSpec[] {
                new CellSpec(2, "遗迹编号", VM_NONE, B_OUTER, B_OUTER, B_INNER, 0, 28),
                new CellSpec(1, nvl(d.trenchCode), VM_NONE, B_OUTER, 0, 0, 0, 0),
                new CellSpec(1, "发掘地点", VM_NONE, B_OUTER, 0, 0, 0, 0),
                new CellSpec(5, nvl(d.location), VM_NONE, B_OUTER, 0, 0, 0, 0),
                new CellSpec(3, "发掘者姓名", VM_NONE, B_OUTER, 0, 0, 0, 0),
                new CellSpec(2, nvl(d.excavator), VM_NONE, B_OUTER, 0, 0, B_THIN, 0),
                new CellSpec(1, "发掘日期", VM_NONE, B_OUTER, B_THIN, 0, B_THIN, 0),
                new CellSpec(1, nvl(d.excavDate), VM_NONE, B_OUTER, B_THIN, 0, B_OUTER, 0)
        };
    }

    /** 表头第一级：编号/类别/器物名称/数量/现状/层次/时代/验收人/备注 */
    private static CellSpec[] head1RowSpecs() {
        return new CellSpec[] {
                new CellSpec(1, "编号", VM_RESTART, 0, B_OUTER, 0, 0, 0),
                new CellSpec(1, "类别", VM_RESTART, 0, 0, 0, 0, 0),
                new CellSpec(3, "器  物  名  称", VM_RESTART, 0, 0, 0, 0, 0),
                new CellSpec(1, "数量", VM_RESTART, 0, 0, 0, 0, 0),
                new CellSpec(4, "现  状", VM_NONE, 0, 0, 0, 0, 0),
                new CellSpec(1, "层次", VM_RESTART, 0, 0, 0, 0, 0),
                new CellSpec(2, "时代", VM_RESTART, 0, 0, 0, 0, 0),
                new CellSpec(1, "验收人", VM_RESTART, 0, 0, 0, 0, 0),
                new CellSpec(2, "备      注", VM_RESTART, 0, 0, 0, B_OUTER, 0)
        };
    }

    /** 表头第二级：整/破/残，其余为纵向合并的续行 */
    private static CellSpec[] head2RowSpecs() {
        return new CellSpec[] {
                new CellSpec(1, "", VM_CONTINUE, 0, B_OUTER, B_INNER, 0, 0),
                new CellSpec(1, "", VM_CONTINUE, 0, 0, 0, 0, 0),
                new CellSpec(3, "", VM_CONTINUE, 0, 0, 0, 0, 0),
                new CellSpec(1, "", VM_CONTINUE, 0, 0, 0, 0, 0),
                CellSpec.plain(1, "整"),
                CellSpec.plain(1, "破"),
                CellSpec.plain(2, "残"),
                new CellSpec(1, "", VM_CONTINUE, 0, 0, 0, 0, 0),
                new CellSpec(2, "", VM_CONTINUE, 0, 0, 0, 0, 0),
                new CellSpec(1, "", VM_CONTINUE, 0, 0, 0, 0, 0),
                new CellSpec(2, "", VM_CONTINUE, 0, 0, B_INNER, B_OUTER, 0)
        };
    }

    /** 数据行：编号/类别/器物名称/数量/整/破/残/层次/时代/验收人/备注 */
    private static CellSpec[] dataRowSpecs(TrenchArtifactVO v) {
        String no = "", cat = "", name = "", qty = "";
        String c1 = "", c2 = "", c3 = "";
        String layer = "", era = "", inspector = "", remark = "";
        if (v != null) {
            no = v.getItemNo() == null ? "" : String.valueOf(v.getItemNo());
            cat = nvl(v.getCategory());
            name = nvl(v.getItemName());
            qty = v.getQuantity() == null ? "" : String.valueOf(v.getQuantity());
            String cond = nvl(v.getCondition());
            c1 = "整".equals(cond) ? "√" : "";
            c2 = "破".equals(cond) ? "√" : "";
            c3 = "残".equals(cond) ? "√" : "";
            layer = nvl(v.getLayerName());
            era = nvl(v.getEra());
            inspector = nvl(v.getInspector());
            remark = nvl(v.getRemark());
        }
        return new CellSpec[] {
                new CellSpec(1, no, VM_NONE, 0, B_OUTER, B_INNER, 0, 0),
                CellSpec.plain(1, cat),
                CellSpec.plain(3, name),
                CellSpec.plain(1, qty),
                CellSpec.plain(1, c1),
                CellSpec.plain(1, c2),
                CellSpec.plain(2, c3),
                CellSpec.plain(1, layer),
                CellSpec.plain(2, era),
                CellSpec.plain(1, inspector),
                new CellSpec(2, remark, VM_NONE, 0, 0, B_INNER, B_OUTER, 0)
        };
    }

    /* ==================== 行 / 单元格构建 ==================== */

    /** 构建一行：按 specs 重建单元格（合并列用 gridSpan，纵向合并用 vMerge） */
    private static void buildRow(XWPFTable table, int rowIndex, CellSpec[] specs, int height) {
        XWPFTableRow row = table.getRow(rowIndex);
        // 清空 POI 默认生成的单元格
        while (row.getTableCells().size() > 0) {
            row.removeCell(0);
        }
        row.setHeight(height);
        row.setHeightRule(TableRowHeightRule.AT_LEAST);
        setRowJustification(row);

        int gridPos = 0;
        for (CellSpec spec : specs) {
            XWPFTableCell cell = row.createCell();
            int width = 0;
            for (int i = 0; i < spec.span && gridPos + i < GRID.length; i++) {
                width += GRID[gridPos + i];
            }
            gridPos += spec.span;

            setCellWidth(cell, width);
            if (spec.span > 1) setGridSpan(cell, spec.span);
            if (spec.vMerge == VM_RESTART) setVMerge(cell, true);
            else if (spec.vMerge == VM_CONTINUE) setVMerge(cell, false);
            setCellBorders(cell, spec);
            setCellText(cell, spec.text, spec.spacing);
        }
    }

    /** 单元格文本：宋体 10.5pt 居中，垂直居中 */
    private static void setCellText(XWPFTableCell cell, String text, int spacing) {
        cell.setText(text == null ? "" : text);
        cell.setVerticalAlignment(XWPFTableCell.XWPFVertAlign.CENTER);
        for (XWPFParagraph p : cell.getParagraphs()) {
            p.setAlignment(ParagraphAlignment.CENTER);
            for (XWPFRun r : p.getRuns()) {
                applyFont(r, FONT, SZ_BODY, false);
                if (spacing > 0) setCharSpacing(r, spacing);
            }
        }
    }

    /* ==================== 底层 XML 辅助 ==================== */

    /** 表格属性：居中、固定布局、表级边框 0.75pt */
    private static void setTableProps(XWPFTable table) {
        CTTblPr pr = table.getCTTbl().getTblPr();
        if (pr == null) pr = table.getCTTbl().addNewTblPr();

        // 表宽：auto（配合固定布局按网格列宽渲染）
        if (pr.isSetTblW()) pr.getTblW().setW(BigInteger.ZERO);
        else pr.addNewTblW().setW(BigInteger.ZERO);
        if (pr.isSetTblW()) pr.getTblW().setType(STTblWidth.AUTO);
        else pr.addNewTblW().setType(STTblWidth.AUTO);

        // 表格居中
        if (pr.isSetJc()) pr.getJc().setVal(STJcTable.CENTER);
        else pr.addNewJc().setVal(STJcTable.CENTER);

        // 固定布局
        if (pr.isSetTblLayout()) pr.getTblLayout().setType(STTblLayoutType.FIXED);
        else pr.addNewTblLayout().setType(STTblLayoutType.FIXED);

        // 表级边框：全部单线 0.75pt
        CTTblBorders borders = pr.isSetTblBorders() ? pr.getTblBorders() : pr.addNewTblBorders();
        setBorder(borders, "top", B_INNER);
        setBorder(borders, "left", B_INNER);
        setBorder(borders, "bottom", B_INNER);
        setBorder(borders, "right", B_INNER);
        setBorder(borders, "insideH", B_INNER);
        setBorder(borders, "insideV", B_INNER);

        // 网格列宽
        CTTblGrid grid = table.getCTTbl().getTblGrid();
        if (grid == null) grid = table.getCTTbl().addNewTblGrid();
        while (grid.sizeOfGridColArray() > 0) grid.removeGridCol(0);
        for (int w : GRID) {
            CTTblGridCol col = grid.addNewGridCol();
            col.setW(BigInteger.valueOf(w));
        }
    }

    /** 单元格宽度 */
    private static void setCellWidth(XWPFTableCell cell, int width) {
        CTTcPr pr = cell.getCTTc().isSetTcPr() ? cell.getCTTc().getTcPr() : cell.getCTTc().addNewTcPr();
        if (pr.isSetTcW()) pr.getTcW().setW(BigInteger.valueOf(width));
        else pr.addNewTcW().setW(BigInteger.valueOf(width));
        if (pr.isSetTcW()) pr.getTcW().setType(STTblWidth.DXA);
        else pr.addNewTcW().setType(STTblWidth.DXA);
    }

    /** 横向合并列数 */
    private static void setGridSpan(XWPFTableCell cell, int span) {
        CTTcPr pr = cell.getCTTc().isSetTcPr() ? cell.getCTTc().getTcPr() : cell.getCTTc().addNewTcPr();
        CTDecimalNumber gs = pr.isSetGridSpan() ? pr.getGridSpan() : pr.addNewGridSpan();
        gs.setVal(BigInteger.valueOf(span));
    }

    /** 纵向合并：restart=true 为起始，false 为续行 */
    private static void setVMerge(XWPFTableCell cell, boolean restart) {
        CTTcPr pr = cell.getCTTc().isSetTcPr() ? cell.getCTTc().getTcPr() : cell.getCTTc().addNewTcPr();
        CTVMerge vm = pr.isSetVMerge() ? pr.getVMerge() : pr.addNewVMerge();
        vm.setVal(restart ? STMerge.RESTART : STMerge.CONTINUE);
    }

    /** 单元格边框：仅写入规格中显式指定的边，其余继承表级边框 */
    private static void setCellBorders(XWPFTableCell cell, CellSpec spec) {
        if (spec.top == 0 && spec.left == 0 && spec.bottom == 0 && spec.right == 0) return;
        CTTcPr pr = cell.getCTTc().isSetTcPr() ? cell.getCTTc().getTcPr() : cell.getCTTc().addNewTcPr();
        CTTcBorders tb = pr.isSetTcBorders() ? pr.getTcBorders() : pr.addNewTcBorders();
        setCellBorder(tb, "top", spec.top);
        setCellBorder(tb, "left", spec.left);
        setCellBorder(tb, "bottom", spec.bottom);
        setCellBorder(tb, "right", spec.right);
    }

    private static void setCellBorder(CTTcBorders tb, String name, int size) {
        if (size <= 0) return;
        CTBorder b;
        if ("top".equals(name)) b = tb.isSetTop() ? tb.getTop() : tb.addNewTop();
        else if ("left".equals(name)) b = tb.isSetLeft() ? tb.getLeft() : tb.addNewLeft();
        else if ("bottom".equals(name)) b = tb.isSetBottom() ? tb.getBottom() : tb.addNewBottom();
        else b = tb.isSetRight() ? tb.getRight() : tb.addNewRight();
        b.setVal(STBorder.SINGLE);
        b.setSz(BigInteger.valueOf(size));
        b.setSpace(BigInteger.ZERO);
        b.setColor("auto");
    }

    private static void setBorder(CTTblBorders borders, String name, int size) {
        CTBorder b;
        if ("top".equals(name)) b = borders.isSetTop() ? borders.getTop() : borders.addNewTop();
        else if ("left".equals(name)) b = borders.isSetLeft() ? borders.getLeft() : borders.addNewLeft();
        else if ("bottom".equals(name)) b = borders.isSetBottom() ? borders.getBottom() : borders.addNewBottom();
        else if ("right".equals(name)) b = borders.isSetRight() ? borders.getRight() : borders.addNewRight();
        else if ("insideH".equals(name)) b = borders.isSetInsideH() ? borders.getInsideH() : borders.addNewInsideH();
        else b = borders.isSetInsideV() ? borders.getInsideV() : borders.addNewInsideV();
        b.setVal(STBorder.SINGLE);
        b.setSz(BigInteger.valueOf(size));
        b.setSpace(BigInteger.ZERO);
        b.setColor("auto");
    }

    /** 行对齐：居中 */
    private static void setRowJustification(XWPFTableRow row) {
        CTTrPr pr = row.getCtRow().isSetTrPr() ? row.getCtRow().getTrPr() : row.getCtRow().addNewTrPr();
        CTJcTable jc = pr.sizeOfJcArray() > 0 ? pr.getJcArray(0) : pr.addNewJc();
        jc.setVal(STJcTable.CENTER);
    }

    /* ==================== 段落 ==================== */

    /** 标题：宋体 24pt 加粗居中，字间距 80 */
    private static void addTitle(XWPFDocument doc, String text) {
        XWPFParagraph p = doc.createParagraph();
        p.setAlignment(ParagraphAlignment.CENTER);
        XWPFRun r = p.createRun();
        r.setText(text);
        applyFont(r, FONT, SZ_TITLE, true);
        setCharSpacing(r, 80);
    }

    /** 页码：宋体 10.5pt 右对齐，右缩进 210 twips */
    private static void addPageNo(XWPFDocument doc, int page) {
        XWPFParagraph p = doc.createParagraph();
        p.setAlignment(ParagraphAlignment.RIGHT);
        CTPPr pPr = p.getCTP().isSetPPr() ? p.getCTP().getPPr() : p.getCTP().addNewPPr();
        CTInd ind = pPr.isSetInd() ? pPr.getInd() : pPr.addNewInd();
        ind.setRight(BigInteger.valueOf(210));
        XWPFRun r = p.createRun();
        r.setText("第  " + page + "  页");
        applyFont(r, FONT, SZ_BODY, false);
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

    /** 字符间距（1/20 磅） */
    private static void setCharSpacing(XWPFRun r, int spacing) {
        CTRPr rPr = r.getCTR().isSetRPr() ? r.getCTR().getRPr() : r.getCTR().addNewRPr();
        CTSignedTwipsMeasure sp = rPr.sizeOfSpacingArray() > 0 ? rPr.getSpacingArray(0) : rPr.addNewSpacing();
        sp.setVal(BigInteger.valueOf(spacing));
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
        mar.setTop(BigInteger.valueOf(1800));
        mar.setBottom(BigInteger.valueOf(1800));
        mar.setLeft(BigInteger.valueOf(1440));
        mar.setRight(BigInteger.valueOf(1440));
        mar.setHeader(BigInteger.valueOf(851));
        mar.setFooter(BigInteger.valueOf(992));
        mar.setGutter(BigInteger.ZERO);
    }

    private static String nvl(String s) { return s == null ? "" : s; }

    private TrenchArtifactDocxBuilder() {}
}
