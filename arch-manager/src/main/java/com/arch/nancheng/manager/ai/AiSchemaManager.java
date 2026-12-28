package com.arch.nancheng.manager.ai;

import com.arch.nancheng.dao.ai.AiQueryMapper;
import com.arch.nancheng.domain.ai.AiSchemaColumn;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.*;

/**
 * AI 查库 Schema 字典管理。
 * <p>参照 SuperSQL 的「schema 注入」思路：从数据库元数据自动读取白名单业务表的
 * 表名、列名、类型与中文注释，拼接成紧凑的 schema 文本注入 LLM 提示词，
 * 让模型知道可以查哪些表、每列含义是什么。轻量实现，不引入向量库。</p>
 * <p>Schema 在首次使用时加载并缓存（数据量小、表结构稳定），提供手动刷新入口。</p>
 */
@Service
public class AiSchemaManager {

    @Autowired
    private AiQueryMapper aiQueryMapper;

    /**
     * 允许 LLM 查询的业务表白名单（只读视图口径）。
     * <p>user_info 已按用户要求纳入白名单，但其密码列 USER_PASSWORD 由 DAO 层排除、
     * 且结果层按可见人员做行级过滤；remember_token（登录令牌）、approval_*（审批流程内部表）
     * 仍刻意排除，缩小攻击面。</p>
     */
    private static final List<String> ALLOWED_TABLES = Arrays.asList(
            "user_info",                      // 用户/人员信息（按用户要求加入）
            "trench_info",                    // 探方
            "trench_register",                // 探方登记
            "trench_small_find_register",     // 小件登记
            "trench_rtk_register",            // RTK 测绘登记
            "trench_drawing_register",        // 绘图登记
            "trench_photograph_register",     // 摄影登记
            "trench_attachment",              // 探方附件
            "relic_info",                     // 遗迹
            "relic_artifact",                 // 出土器物登记
            "relic_artifact_card",            // 器物卡片
            "relic_bone_appraisal",           // 兽骨鉴定
            "relic_pottery_weight",           // 陶片重量统计
            "relic_pottery_count",            // 陶片数量统计
            "relic_pottery_type",             // 器型统计
            "relic_pottery_weight_pattern",   // 重量统计行
            "relic_pottery_count_pattern",    // 数量统计行
            "relic_pottery_type_pattern",     // 器型统计行
            "relic_attachment",               // 遗迹附件
            "diary_info"                      // 发掘日记
    );

    /**
     * 内置中文表名对照：数据库里 TABLE_COMMENT 为空或乱码时用它补全，
     * 让 LLM 能把业务问题正确映射到表（如「出土器物登记表」→ relic_artifact）。
     */
    private static final Map<String, String> TABLE_LABELS = buildTableLabels();

    private static Map<String, String> buildTableLabels() {
        Map<String, String> m = new HashMap<String, String>();
        m.put("user_info", "用户/人员信息表");
        m.put("trench_info", "探方基本信息表");
        m.put("trench_register", "探方登记模块表（探方维度的登记信息，按 TRENCH_CODE 关联；其中 REG_TYPE=3人骨、4兽骨 是探方级登记，不是遗迹级；查询「遗迹的兽骨/骨骼数量」严禁用本表，请用 relic_bone_appraisal）");
        m.put("trench_small_find_register", "探方小件登记表（仅小件，与出土器物无关）");
        m.put("trench_rtk_register", "探方RTK测绘坐标登记（与器物无关）");
        m.put("trench_drawing_register", "探方绘图图纸登记（与器物无关）");
        m.put("trench_photograph_register", "探方摄影照片登记（与器物无关）");
        m.put("trench_attachment", "探方附件表");
        m.put("relic_info", "遗迹基本信息表");
        m.put("relic_artifact", "出土器物登记表（一行一件器物；与探方无关）");
        m.put("relic_artifact_card", "出土器物卡片表（一行一张卡片）");
        m.put("relic_bone_appraisal", "兽骨/动物骨骼鉴定表（按遗迹登记，用 RELIC_CODE 关联遗迹；统计遗迹的兽骨数量用 SUM(QUANTITY)；物种看 SPECIES、骨骼部位看 BONE_NAME）");
        m.put("relic_pottery_weight", "陶片重量统计表（矩阵）");
        m.put("relic_pottery_count", "陶片数量统计表（矩阵）");
        m.put("relic_pottery_type", "陶片器型统计表（矩阵）");
        m.put("relic_pottery_weight_pattern", "陶片重量统计表 纹饰行清单");
        m.put("relic_pottery_count_pattern", "陶片数量统计表 纹饰行清单");
        m.put("relic_pottery_type_pattern", "陶片器型统计表 器形行清单");
        m.put("relic_attachment", "遗迹附件表");
        m.put("diary_info", "发掘日记表");
        return Collections.unmodifiableMap(m);
    }

    /**
     * 业务列名 -> 中文显示名。
     * <p>数据库里大量列的 COLUMN_COMMENT 为空，单靠元数据无法给出中文表头，
     * 因此内置一份完整映射，用于查询结果表头与 Excel 表头展示（不改变数据行 key）。</p>
     */
    private static final Map<String, String> COLUMN_LABELS = buildColumnLabels();

    private static Map<String, String> buildColumnLabels() {
        Map<String, String> m = new HashMap<String, String>();
        // 通用列
        m.put("DB_ID", "主键ID");
        m.put("CREATE_TIME", "创建时间");
        m.put("UPDATE_TIME", "更新时间");
        m.put("DELETE_FLAG", "删除标记");
        m.put("SORT_NO", "排序号");
        m.put("REMARK", "备注");
        // 遗迹 / 探方基本信息
        m.put("RELIC_CODE", "遗迹编号");
        m.put("TRENCH_CODE", "探方编号");
        m.put("TRENCH_NO", "探方号");
        m.put("RELIC_NAME", "遗迹名称");
        m.put("ERA", "年代");
        m.put("ERA_NAME", "年代");
        m.put("YEAR", "年度");
        m.put("EXCAV_YEAR", "发掘年度");
        m.put("PLANE_SHAPE", "遗迹平面形状");
        m.put("PROFILE_SHAPE", "遗迹剖面形状");
        m.put("OPEN_LAYER", "开口层位");
        m.put("DISTURB_SITUATION", "扰乱情况");
        m.put("EXCAV_METHOD", "发掘方式");
        m.put("EXCAV_PROCESS", "发掘经过");
        m.put("REG_CODE", "登记编号");
        m.put("REG_NO", "登记号");
        m.put("REG_TYPE", "登记类型");
        m.put("AREA_CODE", "发掘区号");
        m.put("LEADER_CODE", "负责人编号");
        m.put("LEADER_NAME", "负责人");
        m.put("SITE_NAME", "遗址名称");
        m.put("COORD", "坐标");
        m.put("COORD_DEPTH", "深度(米)");
        m.put("COORD_SOUTH", "南坐标(米)");
        m.put("COORD_WEST", "西坐标(米)");
        m.put("ACCUM_FEATURE", "堆积特点");
        m.put("RELIC_RELATION", "与其他遗迹关系");
        m.put("START_DATE", "开始日期");
        m.put("END_DATE", "结束日期");
        m.put("RECORD_DATE", "日期");
        m.put("RECORD_TIME", "记录时间");
        m.put("WEATHER", "天气");
        // 出土器物登记 / 卡片
        m.put("ITEM_NO", "器物编号");
        m.put("ITEM_NAME", "器物名称");
        m.put("ITEM_CODE", "器物编号");
        m.put("ARTIFACT_NAME", "器物名称");
        m.put("CATEGORY", "类别");
        m.put("QUANTITY", "数量");
        m.put("CONDITION_TYPE", "现状");
        m.put("LAYER_NAME", "层位");
        m.put("INSPECTOR", "验收人");
        m.put("RECORDER", "记录人");
        m.put("UNIT_NAME", "出土单位");
        m.put("MOUTH_INNER_D", "口内径");
        m.put("MOUTH_OUTER_D", "口外径");
        m.put("BASE_INNER_D", "底内径");
        m.put("BASE_OUTER_D", "底外径");
        m.put("MAX_BELLY_D", "最大腹径");
        m.put("MAX_BELLY_H", "最大腹高");
        m.put("TOTAL_HEIGHT", "通高");
        m.put("OTHER_SIZE", "其他尺寸");
        m.put("POTTERY_TYPE", "器型");
        m.put("DESCRIPTION", "描述");
        m.put("MAKING_TRACE", "制作痕迹");
        m.put("USE_TRACE", "使用痕迹");
        m.put("OTHER", "其他");
        // 兽骨鉴定
        m.put("ROW_NO", "行号");
        m.put("SPECIES", "物种");
        m.put("BONE_NAME", "骨骼名称");
        m.put("WEIGHT_G", "重量(g)");
        m.put("WEIGHT", "重量(g)");
        m.put("DATA_JSON", "测量数据");
        m.put("TEXTURE", "质地");
        // 陶片统计
        m.put("TEXTURE_TYPE", "陶质");
        m.put("COLOR_TYPE", "陶色");
        m.put("BODY_COLOR", "胎色");
        m.put("PATTERN_NAME", "纹饰/器形");
        m.put("PIECE_COUNT", "数量");
        // 小件 / RTK / 绘图 / 摄影 / 附件
        m.put("FIND_CODE", "出土编号");
        m.put("COLLECTOR", "采集人");
        m.put("SAMPLE_NAME", "样本名称");
        m.put("SAMPLE_UNIT", "取样单位");
        m.put("RELATED_CODE", "关联编号");
        m.put("SEQ_NO", "登记序号");
        m.put("RTK_CODE", "RTK点位编号");
        m.put("POINT_NAME", "点位名称");
        m.put("MODIFY_POINT_FLAG", "修改点位标记");
        m.put("SECOND_POINT_FLAG", "二次打点标记");
        m.put("SUPP_POINT_FLAG", "补充点位标记");
        m.put("DRAWING_CODE", "绘图号");
        m.put("DRAWING_NAME", "图名");
        m.put("DRAWING_TYPE", "绘图类型");
        m.put("DRAWING_METHOD", "绘图方式");
        m.put("DRAWING_TIME", "绘图时间");
        m.put("DRAFTSMAN", "绘图人");
        m.put("SCALE", "比例");
        m.put("PHOTO_CODE", "摄影号");
        m.put("PHOTOGRAPHER", "拍摄人");
        m.put("PHOTO_CONTENT", "拍摄内容");
        m.put("PHOTO_DIR", "拍摄方向");
        m.put("PHOTO_TYPE", "摄影类型");
        m.put("SHOOT_TIME", "拍摄时间");
        m.put("CAMERA_TYPE", "相机类型");
        m.put("FILE_NAME", "文件名");
        m.put("FILE_TYPE", "文件类型");
        m.put("FILE_URL", "文件路径");
        m.put("UPLOAD_TIME", "上传时间");
        m.put("SUB_TYPE", "附件子分类");
        // 日记
        m.put("USER_CODE", "用户编码");
        m.put("USER_NAME", "用户姓名");
        m.put("DIARY_DATE", "日记日期");
        m.put("DIARY_CONTENT", "日记内容");
        m.put("DIARY_WEATHER", "天气");
        m.put("EXCAVATION_PROGRESS", "探方发掘进度");
        m.put("STRATIGRAPHY_ANALYSIS", "层位关系及现象分析");
        m.put("RELIC_CLEARANCE", "遗迹清理情况");
        m.put("SAMPLE_COLLECTION", "样品采集情况");
        m.put("RECORD_COMPLETION", "记录完成情况");
        m.put("LABOR_STATUS", "用工状况");
        m.put("OTHER_REMARKS", "其他说明");
        m.put("INDOOR_SORTING", "室内整理");
        m.put("IMAGE_1", "图片附件1");
        m.put("IMAGE_2", "图片附件2");
        m.put("IMAGE_3", "图片附件3");
        m.put("TITLE", "标题");
        m.put("STATUS", "状态");
        m.put("ROLE", "角色");
        // 常见聚合别名
        m.put("CNT", "数量");
        m.put("COUNT", "数量");
        m.put("TOTAL", "合计");
        m.put("TOTAL_COUNT", "合计");
        m.put("NUM", "数量");
        m.put("AMOUNT", "数量");
        m.put("AVG", "平均值");
        m.put("SUM", "合计");
        m.put("MAX", "最大值");
        m.put("MIN", "最小值");
        // 多指标统计常用别名（不同业务对象的数量需区分显示）
        m.put("SMALL_FIND_COUNT", "小件数量");
        m.put("HUMAN_BONE_COUNT", "人骨数量");
        m.put("BONE_COUNT", "人骨数量");
        m.put("RELIC_COUNT", "遗迹数量");
        m.put("TRENCH_COUNT", "探方数量");
        m.put("ARTIFACT_COUNT", "器物数量");
        m.put("CARD_COUNT", "器物卡片数量");
        m.put("DIARY_COUNT", "日记数量");
        m.put("REGISTER_COUNT", "登记数量");
        m.put("ATTACHMENT_COUNT", "附件数量");
        m.put("POTTERY_COUNT", "陶片数量");
        m.put("POTTERY_WEIGHT_COUNT", "陶片重量记录数");
        m.put("USER_COUNT", "用户数量");
        m.put("PEOPLE_COUNT", "人员数量");
        return Collections.unmodifiableMap(m);
    }

    /**
     * 把 SQL 结果列名转换为中文显示名。
     * <p>处理表别名前缀（t.COL）、反引号、大小写；映射不到时原样返回。</p>
     */
    public String getColumnLabel(String col) {
        if (col == null) {
            return "";
        }
        String name = col.trim().replace("`", "").replace("\"", "").replace("'", "");
        int dot = name.lastIndexOf('.');
        if (dot >= 0) {
            name = name.substring(dot + 1);
        }
        String upper = name.toUpperCase(Locale.ROOT);
        String label = COLUMN_LABELS.get(upper);
        if (label != null) {
            return label;
        }
        // LLM 常给聚合结果起 xxx_count / count_xxx / total_xxx 之类的别名
        // 若前缀是可识别的业务对象，则生成「业务名+数量/合计」以便多指标区分；否则退化为通用词
        if (upper.endsWith("_COUNT") || upper.startsWith("COUNT_") || upper.endsWith("_CNT") || upper.endsWith("COUNT")) {
            String biz = bizPrefixLabel(stripAggSuffix(upper));
            return biz == null ? "数量" : biz + "数量";
        }
        if (upper.endsWith("_TOTAL") || upper.startsWith("TOTAL_")) {
            String biz = bizPrefixLabel(stripAggSuffix(upper));
            return biz == null ? "合计" : biz + "合计";
        }
        if (upper.endsWith("_NAME") || upper.endsWith("NAME")) {
            return "名称";
        }
        if (upper.endsWith("_CODE") || upper.endsWith("CODE")) {
            return "编号";
        }
        return col;
    }

    /** 去掉聚合统计前后缀，得到业务词前缀，如 SMALL_FIND_COUNT -> SMALL_FIND */
    private static String stripAggSuffix(String upper) {
        String s = upper;
        if (s.startsWith("COUNT_")) {
            s = s.substring("COUNT_".length());
        }
        if (s.startsWith("TOTAL_")) {
            s = s.substring("TOTAL_".length());
        }
        String[] suffixes = {"_COUNT", "_CNT", "_TOTAL", "_SUM", "COUNT", "CNT", "TOTAL", "SUM"};
        for (String suffix : suffixes) {
            if (s.endsWith(suffix) && s.length() > suffix.length()) {
                s = s.substring(0, s.length() - suffix.length());
                break;
            }
        }
        return s;
    }

    /** 业务词前缀 -> 中文，无法识别返回 null */
    private static String bizPrefixLabel(String prefix) {
        if (prefix == null || prefix.isEmpty()) {
            return null;
        }
        String p = prefix.replace("_", "").toUpperCase(Locale.ROOT);
        if (p.contains("SMALLFIND")) { return "小件"; }
        if (p.contains("HUMANBONE")) { return "人骨"; }
        if (p.contains("BONE")) { return "兽骨"; }
        if (p.contains("RELIC")) { return "遗迹"; }
        if (p.contains("TRENCH")) { return "探方"; }
        if (p.contains("ARTIFACT")) { return "器物"; }
        if (p.contains("CARD")) { return "器物卡片"; }
        if (p.contains("DIARY")) { return "日记"; }
        if (p.contains("REGISTER")) { return "登记"; }
        if (p.contains("ATTACHMENT") || p.contains("PHOTO")) { return "附件"; }
        if (p.contains("POTTERY")) { return "陶片"; }
        if (p.contains("USER") || p.contains("PEOPLE") || p.contains("STAFF")) { return "人员"; }
        if (p.contains("APPROVAL")) { return "审批"; }
        return null;
    }

    /** 缓存的 schema 文本 */
    private volatile String cachedSchemaText;

    /**
     * 获取注入提示词的 schema 文本（带缓存）。
     */
    public String getSchemaText() {
        if (cachedSchemaText == null) {
            synchronized (this) {
                if (cachedSchemaText == null) {
                    cachedSchemaText = buildSchemaText();
                }
            }
        }
        return cachedSchemaText;
    }

    /** 手动刷新 schema 缓存（表结构变更后调用）。 */
    public String refresh() {
        synchronized (this) {
            cachedSchemaText = buildSchemaText();
        }
        return cachedSchemaText;
    }

    /** 判断表名是否在白名单内（供 SQL 安全校验使用）。 */
    public boolean isTableAllowed(String table) {
        if (table == null) {
            return false;
        }
        String t = table.trim().replace("`", "").toLowerCase(Locale.ROOT);
        return ALLOWED_TABLES.contains(t);
    }

    public List<String> getAllowedTables() {
        return Collections.unmodifiableList(ALLOWED_TABLES);
    }

    private String buildSchemaText() {
        List<Map<String, Object>> rows = aiQueryMapper.loadSchema(ALLOWED_TABLES);
        // 按表分组，保留列顺序
        LinkedHashMap<String, String> tableComments = new LinkedHashMap<String, String>();
        LinkedHashMap<String, List<AiSchemaColumn>> colsByTable = new LinkedHashMap<String, List<AiSchemaColumn>>();
        for (Map<String, Object> r : rows) {
            String table = str(r.get("TABLE_NAME"));
            String tc = str(r.get("TABLE_COMMENT"));
            // 注释为空或是乱码时，用内置中文表名补全，避免 LLM 把「出土器物登记表」误认成探方登记表
            String label = TABLE_LABELS.get(table);
            if (tc.trim().isEmpty() || tc.indexOf('\ufffd') >= 0 || tc.matches(".*[À-ÿ].*")) {
                tc = label == null ? tc : label;
            } else if (label != null) {
                tc = tc + "（" + label + "）";
            }
            String col = str(r.get("COLUMN_NAME"));
            String type = str(r.get("DATA_TYPE"));
            String comment = str(r.get("COLUMN_COMMENT"));
            tableComments.put(table, tc);
            AiSchemaColumn c = new AiSchemaColumn(table, tc, col, type, comment);
            colsByTable.computeIfAbsent(table, k -> new ArrayList<AiSchemaColumn>()).add(c);
        }

        StringBuilder sb = new StringBuilder();
        // 业务映射前置：小模型对开头信息更敏感，先告诉它中文业务词对应哪张表，再给表结构
        sb.append(buildTermMapping());
        sb.append("\n以下是本系统允许查询的数据库表（仅这些表可查，禁止查询其他表）:\n");
        for (Map.Entry<String, List<AiSchemaColumn>> e : colsByTable.entrySet()) {
            String table = e.getKey();
            sb.append("\n表 ").append(table);
            String tc = tableComments.get(table);
            if (tc != null && !tc.trim().isEmpty()) {
                sb.append("（").append(tc).append("）");
            }
            sb.append(":\n");
            for (AiSchemaColumn c : e.getValue()) {
                sb.append("  - ").append(c.getColumn()).append(" [").append(c.getType()).append(']');
                if (c.getComment() != null && !c.getComment().trim().isEmpty()) {
                    sb.append(" ").append(c.getComment());
                }
                sb.append('\n');
            }
        }
        sb.append("\n其他约定:\n");
        sb.append("- 角色 ROLE: 1=领队, 2=指导老师, 3=组长, 4=学生。\n");
        sb.append("- 审批状态 STATUS 是内部字段，只有用户明确问「审批状态/初审/终审/已通过」时才可使用；其他问题一律不要加 STATUS 条件。\n");
        sb.append("- 删除标记 DELETE_FLAG: 0=未删除（查询业务数据时加 DELETE_FLAG = 0）。\n");
        sb.append("- 日期字段多为 datetime/varchar，比较时请用字符串字面量（如 '2026-01-01'）。\n");
        return sb.toString();
    }

    /** 业务术语到数据表的映射（前置到 schema 开头，务必先读） */
    private static String buildTermMapping() {
        StringBuilder sb = new StringBuilder();
        sb.append("【最重要：先根据问题中的业务词选定正确的表，选错表整条查询就错了】\n");
        sb.append("业务术语到数据表的映射（必须严格遵守，不得混用表）:\n");
        sb.append("1. 「遗迹/灰坑/灰沟/墓葬/房址」→ relic_info（绝不是 trench_info）。\n");
        sb.append("2. 「探方/发掘区/探方编号/探方负责人/一共有几个探方」→ trench_info（只查这一张表，不要 JOIN 其他表）。\n");
        sb.append("3. 只要问题里出现「器物」两个字（含「出土器物」「出土器物登记表」「器物有多少条」）→ 只能查 relic_artifact，禁止查任何带 register 的表。\n");
        sb.append("4. 「器物卡片」→ relic_artifact_card。\n");
        sb.append("5. 【兽骨/动物骨骼归属，极易搞错，必须遵守】按「遗迹」统计兽骨/动物骨骼数量 → 只能用 relic_bone_appraisal，按 RELIC_CODE 关联遗迹，用 SUM(QUANTITY) 汇总；严禁用 trench_register 统计遗迹的兽骨。只有明确说「探方的兽骨/人骨登记」时才用 trench_register 的 REG_TYPE=3(人骨)/4(兽骨)，且按 TRENCH_CODE 关联。\n");
        sb.append("6. 按遗迹统计多个指标时，各子表统一用 RELIC_CODE 与 relic_info 关联：陶片数量→relic_pottery_count、陶片重量→relic_pottery_weight、兽骨→relic_bone_appraisal、出土器物→relic_artifact。不要混用按 TRENCH_CODE 关联的探方表。\n");
        sb.append("7. 人骨没有按遗迹登记的专门表；若问题同时要「遗迹的人骨数量」又没有可用的遗迹级人骨表，用占位 0 AS \"人骨数量\" 并在 reason 说明，绝不能去 trench_register 按 TRENCH_CODE 拼凑。\n");
        sb.append("8. 「探方登记表」→ trench_register；「探方小件/RTK/绘图/摄影登记」→ trench_*_register 对应表。\n");
        sb.append("9. 「陶片重量/数量/器型统计」→ relic_pottery_weight / relic_pottery_count / relic_pottery_type。\n");
        sb.append("10. 「日记/发掘日志/记录完成」→ diary_info。\n");
        sb.append("11. 「用户/人员/队员/姓名/角色/谁负责/联系人」等人员信息 → user_info。\n");
        sb.append("12. 单表能回答的问题禁止 JOIN；列名必须来自下面表结构中真实存在的列，严禁臆造。\n");
        return sb.toString();
    }

    private static String str(Object o) {
        return o == null ? "" : String.valueOf(o);
    }
}
