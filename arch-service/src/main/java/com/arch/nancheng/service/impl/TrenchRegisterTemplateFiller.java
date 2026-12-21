package com.arch.nancheng.service.impl;

import org.apache.poi.xwpf.usermodel.*;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.*;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 探方登记项 Word 导出：以真实登记表模板（.docx）为蓝本填充当前数据。
 *
 * <p>与旧版「代码拼装表格」不同，本填充器直接加载随工程打包的 9 份真实登记表模板
 * （resources/register-templates/），因此导出的文档在标题、抬头信息、表头（含小件表
 * 的「座标（米）→西/南/深」两级表头）、列宽、字体、边框、页面设置上与模板 100% 一致。
 * 处理内容仅两处：</p>
 * <ol>
 *   <li>抬头信息行：把示例的探方号、年度替换为当前探方实际值（保留原 run 字体格式）；</li>
 *   <li>表格数据区：删除全部示例数据行，克隆模板数据行样式后逐行写入当前登记数据。</li>
 * </ol>
 *
 * <p>表头行数按模板固定的结构处理：普通登记表 1 行表头，小件登记表 2 行（含坐标子表头）。
 * 由于模板本身即导入解析器 {@link TrenchRegisterDocReader} 的目标格式，导出文档可直接再次导入。</p>
 */
public final class TrenchRegisterTemplateFiller {

    /** 模板资源名 → 表头行数（小件表为两级表头，共 2 行；其余均为 1 行） */
    private enum Tpl {
        T1("t1_pottery.docx", 1),
        T2("t2_smallfind.docx", 2),
        T3("t3_sample.docx", 1),
        T4("t4_carbon.docx", 1),
        T5("t5_animalbone.docx", 1),
        T6("t6_humanbone.docx", 1),
        T7("t7_drawing.docx", 1),
        T8("t8_photo.docx", 1),
        T9("t9_rtk.docx", 1);

        final String res;
        final int headerRows;

        Tpl(String res, int headerRows) { this.res = res; this.headerRows = headerRows; }
    }

    private static final String RES_DIR = "/register-templates/";

    /** 探方号示例：荥阳各探方模板里的占位值（用于抬头替换） */
    private static final Pattern TRENCH_CODE_PATTERN =
            Pattern.compile("2026XGNT[0-9A-Za-z-]*|T[0-9]{4}-[0-9]+|T[0-9]{4}");

    /**
     * 以真实模板填充生成登记 docx。
     *
     * @param tplKey     模板标识：pottery/smallfind/sample/carbon/animalbone/humanbone/drawing/photo/rtk
     * @param trenchCode 当前探方编号（写入抬头）
     * @param year       当前年度（写入抬头，可空则保留模板值）
     * @param rows       数据行，每行单元格文本列表
     */
    public static byte[] build(String tplKey, String trenchCode, Integer year, List<List<String>> rows) {
        Tpl tpl = resolve(tplKey);
        InputStream is = TrenchRegisterTemplateFiller.class.getResourceAsStream(RES_DIR + tpl.res);
        if (is == null) throw new IllegalStateException("缺少登记表模板资源：" + tpl.res);
        XWPFDocument doc = null;
        try {
            doc = new XWPFDocument(is);
            replaceHeaderInfo(doc, trenchCode, year);
            fillTable(doc, tpl.headerRows, rows);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            doc.write(out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("填充登记表模板失败：" + e.getMessage(), e);
        } finally {
            if (doc != null) try { doc.close(); } catch (Exception ignored) {}
            try { is.close(); } catch (Exception ignored) {}
        }
    }

    private static Tpl resolve(String key) {
        if (key == null) throw new IllegalArgumentException("模板类型不能为空");
        switch (key.trim()) {
            case "pottery": return Tpl.T1;
            case "smallfind": return Tpl.T2;
            case "sample": return Tpl.T3;
            case "carbon": return Tpl.T4;
            case "animalbone": return Tpl.T5;
            case "humanbone": return Tpl.T6;
            case "drawing": return Tpl.T7;
            case "photo": return Tpl.T8;
            case "rtk": return Tpl.T9;
            default: throw new IllegalArgumentException("未知的登记表模板类型：" + key);
        }
    }

    /**
     * 替换抬头中的探方号/年度。
     *
     * <p>模板里的探方号可能被 Word 拆到多个 run（如绘图模板的「2026XGNT6653-3」被拆成
     * 2026XGNT66 / 53 / - / 3 四段），逐 run 替换会漏改。因此改为在段落完整文本上做正则
     * 替换，再把结果写回第一个 run（抬头行 run 字体统一，无格式损失），并删除其余 run。</p>
     */
    private static void replaceHeaderInfo(XWPFDocument doc, String trenchCode, Integer year) {
        for (XWPFParagraph p : doc.getParagraphs()) {
            String text = p.getText();
            if (text == null) continue;
            boolean isInfo = text.contains("探方") || text.contains("年度") || text.contains("遗址");
            if (!isInfo) continue;

            String newText = text;
            if (trenchCode != null && !trenchCode.isEmpty()) {
                newText = TRENCH_CODE_PATTERN.matcher(newText)
                        .replaceAll(Matcher.quoteReplacement(trenchCode));
            }
            if (year != null) {
                newText = newText.replaceAll("(年度\\s*[：:]\\s*)20\\d{2}", "$1" + year);
            }
            if (newText.equals(text)) continue;

            List<XWPFRun> runs = p.getRuns();
            if (runs.isEmpty()) {
                p.createRun().setText(newText);
            } else {
                runs.get(0).setText(newText, 0);
                for (int i = runs.size() - 1; i >= 1; i--) p.removeRun(i);
            }
        }
    }

    /** 清空示例数据行，克隆模板数据行样式逐行写入当前数据 */
    private static void fillTable(XWPFDocument doc, int headerRows, List<List<String>> rows) {
        if (doc.getTables().isEmpty()) throw new IllegalStateException("模板中未找到表格");
        XWPFTable table = doc.getTables().get(0);
        CTTbl ctTbl = table.getCTTbl();
        int total = ctTbl.sizeOfTrArray();
        if (total <= headerRows) throw new IllegalStateException("模板表格缺少数据行样式");

        // 克隆表头行与首个数据行（作为样式模板）
        List<CTRow> headXml = new ArrayList<CTRow>();
        for (int i = 0; i < headerRows; i++) {
            headXml.add((CTRow) ctTbl.getTrArray(i).copy());
        }
        CTRow dataXml = (CTRow) ctTbl.getTrArray(headerRows).copy();

        // 清空所有行
        while (ctTbl.sizeOfTrArray() > 0) ctTbl.removeTr(0);
        // 回填表头（含小件表的两级表头与合并单元格）
        for (int i = 0; i < headXml.size(); i++) {
            ctTbl.insertNewTr(i).set(headXml.get(i));
        }
        // 写入当前数据行（克隆模板数据行样式，逐单元格替换文本）
        if (rows != null) {
            for (List<String> cells : rows) {
                CTRow copy = (CTRow) dataXml.copy();
                XWPFTableRow wrapper = new XWPFTableRow(copy, table);
                int n = Math.min(wrapper.getTableCells().size(), cells == null ? 0 : cells.size());
                for (int c = 0; c < n; c++) {
                    setCellText(wrapper.getTableCells().get(c), cells.get(c));
                }
                ctTbl.addNewTr().set(copy);
            }
        }
    }

    /** 单元格写值：保留首个 run 的字体/字号/对齐，删除多余 run */
    private static void setCellText(XWPFTableCell cell, String text) {
        List<XWPFParagraph> paras = cell.getParagraphs();
        XWPFParagraph p = paras.isEmpty() ? cell.addParagraph() : paras.get(0);
        // 模板的序号列单元格靠 numPr 自动编号（如「1.」），克隆样式后会与写入的文本序号
        // 叠加显示成两个值。这里改为显式文本序号，故移除自动编号定义。
        CTPPr pPr = p.getCTP().getPPr();
        if (pPr != null && pPr.getNumPr() != null) pPr.unsetNumPr();
        List<XWPFRun> runs = p.getRuns();
        String v = text == null ? "" : text;
        if (runs.isEmpty()) {
            p.createRun().setText(v);
        } else {
            runs.get(0).setText(v, 0);
            for (int i = runs.size() - 1; i >= 1; i--) p.removeRun(i);
        }
        for (int i = paras.size() - 1; i >= 1; i--) cell.removeParagraph(i);
    }

    private TrenchRegisterTemplateFiller() {}
}
