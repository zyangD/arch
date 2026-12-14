package com.arch.nancheng.service.impl;

import com.arch.nancheng.domain.relic.RelicArtifactCardVO;
import org.apache.poi.xwpf.usermodel.*;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.*;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.Collections;
import java.util.List;

/**
 * 器物卡片 docx 生成器。
 * 直接以附件《H398器物卡片.docx》为模板：克隆第一张卡片的标题段、元信息段和 12 行表格，
 * 按数据逐张填充，保证导出格式与导入文件完全一致（宋体 12pt、表格列结构/合并方式相同）。
 */
public final class ArtifactCardDocxBuilder {

    private static final String TPL = "/templates/artifact-card-template.docx";

    public static final class DocData {
        public String relicCode = "";
        public String excavYear = "";
        public String trenchNo = "";
        public List<RelicArtifactCardVO> rows;
    }

    public static byte[] build(DocData data) {
        InputStream in = null;
        XWPFDocument doc = null;
        try {
            in = ArtifactCardDocxBuilder.class.getResourceAsStream(TPL);
            if (in == null) throw new IllegalStateException("器物卡片模板缺失：" + TPL);
            doc = new XWPFDocument(in);

            if (doc.getTables().isEmpty() || doc.getParagraphs().size() < 2)
                throw new IllegalStateException("器物卡片模板结构异常：缺少表格或段落");

            // 原型：标题段、元信息段、卡片表格
            CTP protoTitle = (CTP) doc.getParagraphs().get(0).getCTP().copy();
            CTP protoMeta = (CTP) doc.getParagraphs().get(1).getCTP().copy();
            CTTbl protoTable = (CTTbl) doc.getTables().get(0).getCTTbl().copy();

            List<RelicArtifactCardVO> rows = data.rows == null
                    ? Collections.<RelicArtifactCardVO>emptyList() : data.rows;
            int pages = Math.max(1, rows.size());

            // 清空模板正文（保留 sectPr 页面设置）
            CTBody body = doc.getDocument().getBody();
            while (body.sizeOfPArray() > 0) body.removeP(0);
            while (body.sizeOfTblArray() > 0) body.removeTbl(0);

            for (int p = 0; p < pages; p++) {
                RelicArtifactCardVO v = rows.get(p);
                String year = nvl(data.excavYear.isEmpty() ? v.getExcavYear() : data.excavYear);
                String trench = nvl(data.trenchNo.isEmpty() ? v.getTrenchNo() : data.trenchNo);

                // 标题段
                CTP tp = body.addNewP();
                tp.set((CTP) protoTitle.copy());

                // 元信息段（发掘年度 / 探方号 / 页码）
                CTP mp = body.addNewP();
                mp.set((CTP) protoMeta.copy());
                setParagraphText(new XWPFParagraph(mp, doc),
                        "发掘年度：" + year + "     探方号：" + trench
                                + "       第 " + (p + 1) + " 页/共 " + pages + " 页");

                // 卡片表格
                CTTbl ct = body.addNewTbl();
                ct.set((CTTbl) protoTable.copy());
                fillTable(new XWPFTable(ct, doc), v);

                // 每张卡片一页
                if (p < pages - 1) {
                    XWPFParagraph pb = doc.createParagraph();
                    pb.createRun().addBreak(BreakType.PAGE);
                }
            }

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            doc.write(out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("生成器物卡片 docx 失败：" + e.getMessage(), e);
        } finally {
            if (doc != null) try { doc.close(); } catch (Exception ignored) {}
            if (in != null) try { in.close(); } catch (Exception ignored) {}
        }
    }

    /** 按模板表格的单元格位置填入 19 个字段值（标签保持模板原样） */
    private static void fillTable(XWPFTable t, RelicArtifactCardVO v) {
        setCell(t, 0, 1, v.getRegNo());
        setCell(t, 0, 3, v.getItemName());
        setCell(t, 1, 1, v.getItemCode());
        setCell(t, 1, 3, v.getRecorder());
        setCell(t, 2, 1, v.getUnitName());
        setCell(t, 2, 3, v.getEraName());
        setCell(t, 3, 1, v.getMouthInnerD());
        setCell(t, 3, 3, v.getMouthOuterD());
        setCell(t, 4, 1, v.getBaseInnerD());
        setCell(t, 4, 3, v.getBaseOuterD());
        setCell(t, 5, 1, v.getMaxBellyD());
        setCell(t, 5, 3, v.getMaxBellyH());
        setCell(t, 6, 1, v.getTotalHeight());
        setCell(t, 6, 3, v.getOtherSize());
        setCell(t, 7, 1, v.getPotteryType());
        setCell(t, 8, 1, v.getDescription());
        setCell(t, 9, 1, v.getMakingTrace());
        setCell(t, 10, 1, v.getUseTrace());
        setCell(t, 11, 1, v.getOther());
    }

    /** 填单元格：复用首个 run 的字体格式（模板为宋体12pt居中） */
    private static void setCell(XWPFTable t, int r, int c, String text) {
        XWPFTableRow row = t.getRow(r);
        if (row == null) return;
        XWPFTableCell cell = row.getCell(c);
        if (cell == null) return;
        List<XWPFParagraph> ps = cell.getParagraphs();
        XWPFParagraph p = ps.isEmpty() ? cell.addParagraph() : ps.get(0);
        List<XWPFRun> runs = p.getRuns();
        XWPFRun run;
        if (runs.isEmpty()) {
            run = p.createRun();
            run.setFontFamily("宋体");
            run.setFontSize(12);
            p.setAlignment(ParagraphAlignment.CENTER);
        } else {
            run = runs.get(0);
            for (int i = runs.size() - 1; i >= 1; i--) p.removeRun(i);
        }
        run.setText(text == null ? "" : text, 0);
    }

    /** 替换段落文本但保留首个 run 的字体格式 */
    private static void setParagraphText(XWPFParagraph p, String text) {
        List<XWPFRun> runs = p.getRuns();
        XWPFRun run;
        if (runs.isEmpty()) {
            run = p.createRun();
            run.setFontFamily("宋体");
            run.setFontSize(10);
        } else {
            run = runs.get(0);
            for (int i = runs.size() - 1; i >= 1; i--) p.removeRun(i);
        }
        run.setText(text, 0);
    }

    private static String nvl(String s) { return s == null ? "" : s; }

    private ArtifactCardDocxBuilder() {}
}
