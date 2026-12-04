package com.arch.nancheng.service.impl;

import com.arch.nancheng.domain.relic.PotteryPatternVO;
import com.arch.nancheng.domain.relic.RelicInfoDO;
import com.arch.nancheng.domain.relic.RelicPotteryWeightDO;
import com.arch.nancheng.domain.relic.RelicPotteryWeightPatternVO;
import com.arch.nancheng.domain.relic.RelicPotteryWeightRequestVO;
import com.arch.nancheng.domain.relic.RelicPotteryWeightVO;
import com.arch.nancheng.manager.PotteryPatternManager;
import com.arch.nancheng.manager.RelicInfoManager;
import com.arch.nancheng.manager.RelicPotteryWeightManager;
import com.arch.nancheng.manager.RelicPotteryWeightPatternManager;
import com.arch.nancheng.manager.assembles.RelicPotteryWeightManagerAssembles;
import com.arch.nancheng.service.RelicPotteryWeightService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 陶片重量统计表 Service 实现类
 * <p>
 * 通过注入 manager 层的 Manager 完成业务数据获取与写入，
 * 业务逻辑与数据访问解耦。
 * </p>
 */
@Service
public class RelicPotteryWeightServiceImpl implements RelicPotteryWeightService {

    /**
     * 陶片重量统计表 Manager，由 manager 层提供
     */
    @Autowired
    private RelicPotteryWeightManager relicPotteryWeightManager;

    /**
     * 纹饰字典 Manager，由 manager 层提供
     */
    @Autowired
    private PotteryPatternManager potteryPatternManager;

    /**
     * 遗迹信息 Manager（导出 Word 时需要遗迹编号、探方号、发掘年度）
     */
    @Autowired
    private RelicInfoManager relicInfoManager;

    /**
     * 陶片纹饰行清单 Manager，由 manager 层提供
     * <p>行清单是「矩阵有哪些纹饰行、按什么顺序排」的唯一真相。</p>
     */
    @Autowired
    private RelicPotteryWeightPatternManager patternManager;

    /** 陶质取值范围：1=夹砂，2=泥质 */
    private static final int TEXTURE_MIN = 1;
    private static final int TEXTURE_MAX = 2;

    /** 陶色取值范围：1=红，2=灰，3=褐，4=黑，5=黑皮 */
    private static final int COLOR_MIN = 1;
    private static final int COLOR_MAX = 5;

    /** 陶质分组：1=夹砂，2=泥质（与 Word 模板列序一致） */
    private static final int[] TEXTURE_GROUPS = {1, 2};

    /** 陶色列序：红、灰、褐、黑、黑皮（与 Word 模板列序一致） */
    private static final int[] COLOR_ITEMS = {1, 2, 3, 4, 5};

    /** 黑皮列的胎色：与网页端 COLOR_ITEMS 保持一致（黑皮为胎色分类，红褐胎为其细分） */
    private static final String BODY_COLOR_BLACK = "红褐胎";

    @Override
    public List<RelicPotteryWeightVO> listByRelicCode(String relicCode) {
        return relicPotteryWeightManager.selectByRelicCode(relicCode);
    }

    @Override
    public List<RelicPotteryWeightVO> listByRelicCodeAndLayer(String relicCode, String layerName) {
        return relicPotteryWeightManager.selectByRelicCodeAndLayer(relicCode, layerName);
    }

    @Override
    public void savePotteryWeight(RelicPotteryWeightRequestVO requestVO) {
        if (requestVO == null) {
            throw new IllegalArgumentException("重量数据不能为空");
        }
        validateBase(requestVO.getRelicCode(), requestVO.getTextureType(), requestVO.getColorType(),
                requestVO.getPatternName());
        RelicPotteryWeightDO d = RelicPotteryWeightManagerAssembles.convertToRelicPotteryWeightDO(requestVO);
        if (d.getWeight() == null) {
            d.setWeight(BigDecimal.ZERO);
        }
        // 纹饰若不在字典中，自动登记，保证字典与实际数据一致
        potteryPatternManager.ensurePattern(d.getPatternName());
        relicPotteryWeightManager.saveRelicPotteryWeight(d);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int importPotteryWeightBatch(RelicPotteryWeightRequestVO requestVO) {
        if (requestVO == null) {
            throw new IllegalArgumentException("导入内容不能为空");
        }
        validateBase(requestVO.getRelicCode(), null, null, null);

        List<RelicPotteryWeightRequestVO.Item> items = requestVO.getItems();
        // ★ 允许「有纹饰行但无数值」：用户在 Excel 里预留了空白纹饰行，
        //   此时 items 为空但 patternRows 非空，导入目的只是按剪贴板顺序重建行清单。
        List<String> requestPatternRows = new ArrayList<String>();
        if (requestVO.getPatternRows() != null) {
            for (String name : requestVO.getPatternRows()) {
                if (name == null) {
                    continue;
                }
                String trimmed = name.trim();
                if (!trimmed.isEmpty() && !requestPatternRows.contains(trimmed)) {
                    requestPatternRows.add(trimmed);
                }
            }
        }
        if ((items == null || items.isEmpty()) && requestPatternRows.isEmpty()) {
            throw new IllegalArgumentException("没有可导入的数据");
        }
        if (items == null) {
            items = new ArrayList<RelicPotteryWeightRequestVO.Item>();
        }
        String relicCode = requestVO.getRelicCode().trim();
        String layerName = requestVO.getLayerName() == null ? "" : requestVO.getLayerName().trim();
        String mode = requestVO.getMode() == null ? "cover" : requestVO.getMode().trim();

        // replace 模式：先清空该遗迹该层位的全部数据
        if ("replace".equalsIgnoreCase(mode)) {
            relicPotteryWeightManager.deleteByRelicCodeAndLayer(relicCode, layerName);
        }

        List<RelicPotteryWeightDO> list = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        // ★ 记录纹饰首次出现的顺序（导入项顺序 = 剪贴板中的行顺序），
        //   作为行清单的兜底顺序
        List<String> patternOrder = new ArrayList<String>();
        for (RelicPotteryWeightRequestVO.Item item : items) {
            if (item == null) {
                continue;
            }
            // 逐项校验
            if (item.getTextureType() == null
                    || item.getTextureType() < TEXTURE_MIN || item.getTextureType() > TEXTURE_MAX) {
                throw new IllegalArgumentException("陶质取值非法：" + item.getTextureType() + "（应为 1=夹砂 或 2=泥质）");
            }
            if (item.getColorType() == null
                    || item.getColorType() < COLOR_MIN || item.getColorType() > COLOR_MAX) {
                throw new IllegalArgumentException("陶色取值非法：" + item.getColorType() + "（应为 1~5）");
            }
            if (isBlank(item.getPatternName())) {
                throw new IllegalArgumentException("存在纹饰名称为空的行，请补齐后再导入");
            }
            if (item.getWeight() == null || item.getWeight().compareTo(BigDecimal.ZERO) < 0) {
                throw new IllegalArgumentException("纹饰「" + item.getPatternName() + "」的重量非法");
            }
            // 同一批次内重复的格只保留最后一次，避免同批自相覆盖
            String key = item.getTextureType() + "|" + item.getColorType() + "|"
                    + (item.getBodyColor() == null ? "" : item.getBodyColor().trim()) + "|"
                    + item.getPatternName().trim();
            if (!seen.add(key)) {
                for (int i = list.size() - 1; i >= 0; i--) {
                    RelicPotteryWeightDO exist = list.get(i);
                    if (key.equals(exist.getTextureType() + "|" + exist.getColorType() + "|"
                            + (exist.getBodyColor() == null ? "" : exist.getBodyColor()) + "|"
                            + exist.getPatternName())) {
                        list.remove(i);
                        break;
                    }
                }
            }
            // 纹饰自动登记到字典（字典只作命名登记簿，不决定行序）
            potteryPatternManager.ensurePattern(item.getPatternName());
            // ★ 记录纹饰首次出现顺序
            String pn = item.getPatternName().trim();
            if (!patternOrder.contains(pn)) {
                patternOrder.add(pn);
            }
            list.add(RelicPotteryWeightManagerAssembles.convertToRelicPotteryWeightDO(item, relicCode, layerName));
        }

        if (list.isEmpty()) {
            throw new IllegalArgumentException("没有可导入的数据");
        }
        int n = relicPotteryWeightManager.upsertBatch(list);

        // ★★ 重建该遗迹的纹饰行清单：行集合与行序完全由用户剪贴板内容决定
        //   前端传来的 patternRows 即剪贴板中的纹饰顺序（已去重），
        //   未传时退化为「导入项中纹饰首次出现的顺序」。
        List<String> rowOrder = new ArrayList<String>();
        if (requestVO.getPatternRows() != null) {
            for (String name : requestVO.getPatternRows()) {
                if (name == null) {
                    continue;
                }
                String trimmed = name.trim();
                if (!trimmed.isEmpty() && !rowOrder.contains(trimmed)) {
                    rowOrder.add(trimmed);
                }
            }
        }
        if (rowOrder.isEmpty()) {
            rowOrder.addAll(patternOrder);
        }
        if (!"replace".equalsIgnoreCase(mode)) {
            // cover 模式：保留本次未出现但已有的纹饰行，避免误删行
            for (String existing : listPatternRows(relicCode)) {
                if (!rowOrder.contains(existing)) {
                    rowOrder.add(existing);
                }
            }
        } else {
            // replace 模式：本层位数据已清空，但其它层位可能仍有该纹饰，
            // 仍需保留这些行，否则别的层位数据会变成「无行可挂」
            for (String existing : listPatternRows(relicCode)) {
                if (!rowOrder.contains(existing) && hasDataOfPattern(relicCode, existing)) {
                    rowOrder.add(existing);
                }
            }
        }
        try {
            patternManager.rebuildByPatternNames(relicCode, rowOrder);
        } catch (Exception e) {
            // ★ 行清单表尚未建时不能连带数据一起回滚：
            //   重量数据照常入库，仅行序退化为「按数据出现顺序」
        }
        return n;
    }

    /**
     * 判断某遗迹下是否存在该纹饰的重量数据（跨层位）
     */
    private boolean hasDataOfPattern(String relicCode, String patternName) {
        List<RelicPotteryWeightVO> rows = relicPotteryWeightManager.selectByRelicCode(relicCode.trim());
        if (rows == null) {
            return false;
        }
        for (RelicPotteryWeightVO r : rows) {
            if (r.getPatternName() != null && r.getPatternName().trim().equals(patternName.trim())) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void deletePotteryWeight(String dbId) {
        if (isBlank(dbId)) {
            throw new IllegalArgumentException("缺少主键，无法删除");
        }
        relicPotteryWeightManager.deleteByDbId(dbId.trim());
    }

    @Override
    public String getRelicCodeByDbId(String dbId) {
        if (isBlank(dbId)) {
            return null;
        }
        return relicPotteryWeightManager.getRelicCodeByDbId(dbId.trim());
    }

    @Override
    public List<PotteryPatternVO> listPatterns() {
        return potteryPatternManager.selectAllOrdered();
    }

    /* ==================== 纹饰行清单（行集合与行序的唯一真相） ==================== */

    @Override
    public List<String> listPatternRows(String relicCode) {
        if (isBlank(relicCode)) {
            return new ArrayList<String>();
        }
        List<String> rows = new ArrayList<String>();
        // ★ 行清单表可能尚未建（DDL 由用户自行执行），此时降级为「空清单」，
        //   前端会退化为「按数据中纹饰的出现顺序」渲染，不影响录入与导出
        try {
            for (RelicPotteryWeightPatternVO v : patternManager.selectByRelicCode(relicCode.trim())) {
                if (v != null && v.getPatternName() != null && !v.getPatternName().trim().isEmpty()) {
                    rows.add(v.getPatternName().trim());
                }
            }
        } catch (Exception e) {
            return new ArrayList<String>();
        }
        return rows;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deletePatternRow(String relicCode, String patternName) {
        if (isBlank(relicCode)) {
            throw new IllegalArgumentException("遗迹编号不能为空");
        }
        if (isBlank(patternName)) {
            throw new IllegalArgumentException("纹饰名称不能为空");
        }
        // ★ 必须连同该纹饰的重量记录一并删除：
        //   行清单删掉后，若重量数据还在，前端「数据中存在但行清单中没有」的兼容逻辑
        //   会把该纹饰重新补回矩阵，表现为「删了又出现」
        relicPotteryWeightManager.deleteByRelicCodeAndPattern(relicCode.trim(), patternName.trim());
        try {
            patternManager.deletePattern(relicCode.trim(), patternName.trim());
        } catch (Exception e) {
            throw new IllegalArgumentException("删除纹饰行失败：纹饰行清单表尚未初始化，请先执行建表脚本");
        }
    }

    /* ==================== Word 附件导入 ==================== */

    /**
     * 解析「陶片重量统计表」Word 附件中的表格
     * <p>
     * ★ 文档里的表格按「Excel 复制到剪贴板」的语义展开合并单元格后转成 TSV：
     * 横向合并（gridSpan）铺满其跨越的列、纵向合并（vMerge）继承合并区内容，
     * 单元格内换行转垂直制表符。得到的列位与网页矩阵、Word 模板严格一致，
     * 前端按固定列模型解析即可 —— 纹饰行由文档决定，列固定不变。
     * </p>
     */
    @Override
    public String parseDocxTable(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("请选择要导入的 Word 文件");
        }
        String name = file.getOriginalFilename();
        if (name != null && name.toLowerCase().endsWith(".doc")) {
            throw new IllegalArgumentException("请上传 .docx 格式的 Word 文件（旧版 .doc 格式请先另存为 .docx）");
        }
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw new IllegalArgumentException("读取上传文件失败：" + e.getMessage());
        }
        return PotteryWeightDocxReader.extractTableTsv(bytes);
    }

    /* ==================== Word 导出 ==================== */

    @Override
    public byte[] exportTemplateDocx(String relicCode, String recorderName) {
        if (isBlank(relicCode)) {
            throw new IllegalArgumentException("遗迹编号不能为空");
        }
        RelicInfoDO relic = relicInfoManager.selectByRelicCode(relicCode.trim());
        if (relic == null) {
            throw new IllegalArgumentException("遗迹不存在：" + relicCode);
        }
        PotteryWeightDocxBuilder.DocPatch patch = new PotteryWeightDocxBuilder.DocPatch();
        fillHeaderInfo(patch, relic, recorderName);
        // 表格内容为空：不填充任何纹饰行（applyTable 遇空 patternFills 会跳过表格改写）
        return PotteryWeightDocxBuilder.build(patch);
    }

    @Override
    public byte[] exportStatDocx(String relicCode, String recorderName) {
        if (isBlank(relicCode)) {
            throw new IllegalArgumentException("遗迹编号不能为空");
        }
        RelicInfoDO relic = relicInfoManager.selectByRelicCode(relicCode.trim());
        if (relic == null) {
            throw new IllegalArgumentException("遗迹不存在：" + relicCode);
        }
        List<RelicPotteryWeightVO> rows = relicPotteryWeightManager.selectByRelicCode(relicCode.trim());
        if (rows == null || rows.isEmpty()) {
            throw new IllegalArgumentException("该遗迹暂无陶片重量统计数据，请先录入后再导出");
        }

        // ★ 纹饰顺序：行清单优先（行清单由剪贴板导入时按剪贴板顺序写入），
        //   数据里存在但行清单中没有的纹饰（历史数据）追加在后面 —— 与网页端一致
        List<String> patterns = new ArrayList<>();
        for (String p : listPatternRows(relicCode.trim())) {
            if (!patterns.contains(p)) {
                patterns.add(p);
            }
        }
        for (RelicPotteryWeightVO r : rows) {
            String pn = r.getPatternName() == null ? null : r.getPatternName().trim();
            if (pn != null && !pn.isEmpty() && !patterns.contains(pn)) {
                patterns.add(pn);
            }
        }

        // 按 (陶质|陶色|胎色|纹饰) 建索引，同键取最后一条（与网页端 buildIndex 行为一致）
        Map<String, BigDecimal> index = new LinkedHashMap<String, BigDecimal>();
        for (RelicPotteryWeightVO r : rows) {
            String key = cellKey(r.getTextureType(), r.getColorType(), r.getBodyColor(), r.getPatternName());
            index.put(key, r.getWeight());
        }

        // 各列小计、各陶质分组小计、总计
        BigDecimal[] columnSum = new BigDecimal[10];
        for (int i = 0; i < columnSum.length; i++) {
            columnSum[i] = BigDecimal.ZERO;
        }
        BigDecimal[] textureSum = new BigDecimal[TEXTURE_GROUPS.length];
        for (int i = 0; i < textureSum.length; i++) {
            textureSum[i] = BigDecimal.ZERO;
        }
        BigDecimal grand = BigDecimal.ZERO;

        PotteryWeightDocxBuilder.DocPatch patch = new PotteryWeightDocxBuilder.DocPatch();
        fillHeaderInfo(patch, relic, recorderName);

        // ★★ 必须「先算完所有行的合计与总计，再统一算行百分比」。
        //   早期实现是在遍历纹饰的循环里边累加 grand 边算行百分比，导致每行的分母是
        //   「到目前为止的累计值」而不是最终总计 —— 第一个纹饰永远是 100%，
        //   且越靠后的行分母越大、数值越小，与网页端弹窗（分母恒为总计）完全对不上。
        List<BigDecimal> rowTotals = new ArrayList<BigDecimal>();

        for (String pn : patterns) {
            PotteryWeightDocxBuilder.PatternFill fill = new PotteryWeightDocxBuilder.PatternFill(pn);
            BigDecimal rowTotal = BigDecimal.ZERO;
            for (int gi = 0; gi < TEXTURE_GROUPS.length; gi++) {
                for (int ci = 0; ci < COLOR_ITEMS.length; ci++) {
                    int col = gi * COLOR_ITEMS.length + ci;
                    String body = COLOR_ITEMS[ci] == 5 ? BODY_COLOR_BLACK : "";
                    BigDecimal v = index.get(cellKey(TEXTURE_GROUPS[gi], COLOR_ITEMS[ci], body, pn));
                    if (v == null) {
                        continue;
                    }
                    rowTotal = rowTotal.add(v);
                    columnSum[col] = columnSum[col].add(v);
                    textureSum[gi] = textureSum[gi].add(v);
                    grand = grand.add(v);
                    fill.colorValues[col] = formatWeight(v);
                }
            }
            fill.rowTotal = formatWeight(rowTotal);
            rowTotals.add(rowTotal);
            patch.patternFills.add(fill);
        }

        // 总计已确定，再逐行计算行百分比（口径：占总计的比例，与网页端一致）
        for (int i = 0; i < patch.patternFills.size(); i++) {
            patch.patternFills.get(i).rowPct = formatPercent(rowTotals.get(i), grand);
        }

        // 汇总区：列小计 / 列百分比 / 陶质分组小计 / 陶质分组百分比 / 总计
        for (int i = 0; i < 10; i++) {
            patch.columnSubtotals[i] = formatWeight(columnSum[i]);
            patch.columnPcts[i] = formatPercent(columnSum[i], grand);
        }
        patch.groupTotal1 = formatWeight(textureSum[0]);
        patch.groupTotal2 = formatWeight(textureSum[1]);
        patch.groupPct1 = formatPercent(textureSum[0], grand);
        patch.groupPct2 = formatPercent(textureSum[1], grand);
        patch.grandTotal = formatWeight(grand);
        // ★ 与网页端弹窗完全一致：汇总区最右列（百分比）显示 100（不带 % 号）
        patch.grandPct = grand.compareTo(BigDecimal.ZERO) == 0 ? "" : "100";

        return PotteryWeightDocxBuilder.build(patch);
    }

    /**
     * 填充 Word 抬头信息（发掘年度、探方号、单位号、统计人、填表时间）
     * <p>模板抬头被拆成多个 run，这里按整段纯文本做正则替换后整段重写。</p>
     */
    private void fillHeaderInfo(PotteryWeightDocxBuilder.DocPatch patch, RelicInfoDO relic, String recorderName) {
        // 模板抬头原文：「发掘年度：2024        探方号：T6360-1      单位号：H398          」
        // 用正则把年份/探方号/单位号的值替换掉，保留原有的间隔空格
        PotteryWeightDocxBuilder.ParagraphRewrite info =
                new PotteryWeightDocxBuilder.ParagraphRewrite("发掘年度：");
        info.replaceRegex("发掘年度：\\s*\\d+", "发掘年度：" + (relic.getYear() == null ? "" : String.valueOf(relic.getYear())));
        info.replaceRegex("探方号：\\s*\\S+", "探方号：" + nullToEmpty(relic.getTrenchCode()));
        info.replaceRegex("单位号：\\s*\\S+", "单位号：" + nullToEmpty(relic.getRelicCode()));
        patch.paragraphRewrites.add(info);

        // 模板末尾一行：「统计人：                填表时间：                   审核者：」
        PotteryWeightDocxBuilder.ParagraphRewrite tail =
                new PotteryWeightDocxBuilder.ParagraphRewrite("统计人：");
        tail.replaceRegex("统计人：\\s*", "统计人：" + nullToEmpty(recorderName) + "        ");
        tail.replaceRegex("填表时间：\\s*", "填表时间：" + new SimpleDateFormat("yyyy-MM-dd").format(new Date()) + "        ");
        patch.paragraphRewrites.add(tail);
    }

    /**
     * 单元格唯一键：陶质|陶色|胎色|纹饰
     */
    private String cellKey(Integer textureType, Integer colorType, String bodyColor, String patternName) {
        return textureType + "|" + colorType + "|" + (bodyColor == null ? "" : bodyColor.trim()) + "|"
                + (patternName == null ? "" : patternName.trim());
    }

    /**
     * 重量格式化：整数不带小数，小数最多保留 3 位（去掉尾随 0），与网页端 fmtNum 一致
     */
    private String formatWeight(BigDecimal v) {
        if (v == null) {
            return "";
        }
        BigDecimal scaled = v.setScale(3, RoundingMode.HALF_UP).stripTrailingZeros();
        if (scaled.scale() <= 0) {
            return scaled.toBigInteger().toString();
        }
        return scaled.toPlainString();
    }

    /**
     * 百分比格式化：占总计的比例，保留 2 位小数 + %，与网页端 fmtPct 一致
     */
    private String formatPercent(BigDecimal part, BigDecimal total) {
        if (part == null || total == null || total.compareTo(BigDecimal.ZERO) == 0) {
            return "";
        }
        BigDecimal pct = part.multiply(BigDecimal.valueOf(100))
                .divide(total, 2, RoundingMode.HALF_UP)
                .stripTrailingZeros();
        if (pct.scale() <= 0) {
            return pct.toBigInteger().toString() + "%";
        }
        return pct.toPlainString() + "%";
    }

    private String nullToEmpty(String s) {
        return s == null ? "" : s.trim();
    }

    /**
     * 校验公共必填项
     */
    private void validateBase(String relicCode, Integer textureType, Integer colorType, String patternName) {
        if (isBlank(relicCode)) {
            throw new IllegalArgumentException("遗迹编号不能为空");
        }
        if (textureType != null && (textureType < TEXTURE_MIN || textureType > TEXTURE_MAX)) {
            throw new IllegalArgumentException("陶质取值非法：" + textureType + "（应为 1=夹砂 或 2=泥质）");
        }
        if (colorType != null && (colorType < COLOR_MIN || colorType > COLOR_MAX)) {
            throw new IllegalArgumentException("陶色取值非法：" + colorType + "（应为 1~5）");
        }
        if (patternName != null && isBlank(patternName)) {
            throw new IllegalArgumentException("纹饰名称不能为空");
        }
    }

    private boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }

}
