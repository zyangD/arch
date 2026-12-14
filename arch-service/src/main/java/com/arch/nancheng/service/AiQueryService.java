package com.arch.nancheng.service;

import com.arch.nancheng.common.exception.ClientException;
import com.arch.nancheng.domain.ai.AiQueryResult;
import com.arch.nancheng.domain.user.UserInfoDO;
import com.arch.nancheng.manager.ai.AiQueryManager;
import com.arch.nancheng.manager.ai.AiSchemaManager;
import com.arch.nancheng.service.ai.AiLlmClient;
import com.arch.nancheng.service.ai.AiSqlGuard;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.*;

/**
 * 自然语言查库编排服务。
 * <p>参照 SuperSQL 的核心链路：自然语言 →（schema + 规则）提示词 → LLM 生成 SQL →
 * 安全护栏校验加固 → 注入数据权限 → 只读执行 → 结果行级过滤 → 结构化返回。
 * LLM 只负责"把问题翻译成 SQL"，数值一律来自数据库真实执行结果，摘要也基于结果集生成、
 * 绝不编造数字。</p>
 */
@Service
public class AiQueryService {

    private static final Logger log = LoggerFactory.getLogger(AiQueryService.class);

    @Autowired
    private AiLlmClient aiLlmClient;

    @Autowired
    private AiSqlGuard aiSqlGuard;

    @Autowired
    private AiSchemaManager aiSchemaManager;

    @Autowired
    private AiQueryManager aiQueryManager;

    @Autowired
    private DataPermissionService dataPermissionService;

    /** 用户问题长度上限 */
    private static final int MAX_QUESTION_LEN = 500;

    /**
     * 执行自然语言查库。
     */
    public AiQueryResult query(String question, UserInfoDO user) {
        long start = System.currentTimeMillis();
        if (question == null || question.trim().isEmpty()) {
            throw new ClientException("问题不能为空");
        }
        question = question.trim();
        if (question.length() > MAX_QUESTION_LEN) {
            throw new ClientException("问题过长（最多 " + MAX_QUESTION_LEN + " 字）");
        }
        if (user == null) {
            throw new ClientException("未登录或会话已失效");
        }

        // 1. 可见数据范围（供提示词约束 + 结果兜底）
        List<String> visibleCodes = dataPermissionService.getVisibleUserCodes(user);

        // 2. 构造提示词：schema + 安全规则 + 权限约束
        String systemPrompt = buildSystemPrompt(visibleCodes);
        String userPrompt = "用户问题：" + question + "\n请只输出 JSON：{\"sql\":\"SELECT ...\", \"reason\":\"简要说明\"}";

        // 3. LLM 生成 SQL
        String rawSql = aiLlmClient.generateSql(systemPrompt, userPrompt);
        log.info("AI查库 LLM 生成 SQL: {}", rawSql);

        // 4. 安全护栏校验加固
        AiSqlGuard.Result guarded;
        try {
            guarded = aiSqlGuard.validate(rawSql);
        } catch (SecurityException e) {
            log.warn("AI查库 SQL 被安全护栏拦截: {}", e.getMessage());
            throw new ClientException("查询未被允许：" + e.getMessage());
        }

        // 5. 只读执行 + 数据权限行级过滤
        List<Map<String, Object>> rows;
        try {
            rows = aiQueryManager.execute(guarded.getSql(), guarded.getLimit(), user, visibleCodes);
        } catch (Exception e) {
            log.error("AI查库执行失败: {}", e.getMessage());
            throw new ClientException("查询执行失败：" + safeMsg(e));
        }

        // 6. 组装结果
        AiQueryResult result = new AiQueryResult();
        result.setQuestion(question);
        result.setSql(guarded.getSql());
        List<String> columns = rows.isEmpty()
                ? Collections.<String>emptyList()
                : new ArrayList<String>(rows.get(0).keySet());
        // 过滤掉主键列 DB_ID（含表前缀/反引号形式），用户无需看到内部主键
        List<String> kept = new ArrayList<String>();
        for (String c : columns) {
            String normalized = normalizeColumn(c);
            if ("DB_ID".equalsIgnoreCase(normalized)) {
                continue;
            }
            kept.add(c);
        }
        columns = kept;
        // 按保留列重建数据行，确保行内不含主键列
        if (!rows.isEmpty()) {
            List<Map<String, Object>> cleaned = new ArrayList<Map<String, Object>>();
            for (Map<String, Object> row : rows) {
                Map<String, Object> nr = new LinkedHashMap<String, Object>();
                for (String c : columns) {
                    nr.put(c, row.get(c));
                }
                cleaned.add(nr);
            }
            rows = cleaned;
        }
        result.setColumns(columns);
        // 生成与 columns 一一对应的中文表头（数据库列名作为数据行 key 保持不变）
        List<String> labels = new ArrayList<String>();
        for (String c : columns) {
            labels.add(aiSchemaManager.getColumnLabel(c));
        }
        result.setColumnLabels(labels);
        result.setRows(rows);
        result.setRowCount(rows.size());
        result.setTruncated(rows.size() >= guarded.getLimit());
        result.setSummary(buildSummary(rows, guarded.getLimit()));
        result.setCostMs(System.currentTimeMillis() - start);
        return result;
    }

    /**
     * 基于结果集生成摘要：只描述行数与列名，不编造任何具体数值。
     */
    private String buildSummary(List<Map<String, Object>> rows, int limit) {
        if (rows == null || rows.isEmpty()) {
            return "查询完成，没有匹配的数据。";
        }
        StringBuilder sb = new StringBuilder();
        sb.append("查询完成，共返回 ").append(rows.size()).append(" 条记录");
        if (rows.size() >= limit) {
            sb.append("（已达行数上限 ").append(limit).append("，结果可能被截断）");
        }
        sb.append("。字段：");
        Map<String, Object> first = rows.get(0);
        int i = 0;
        for (String key : first.keySet()) {
            if (i++ > 0) {
                sb.append("、");
            }
            sb.append(aiSchemaManager.getColumnLabel(key));
            if (i >= 12) {
                sb.append(" 等");
                break;
            }
        }
        sb.append("。");
        return sb.toString();
    }

    private String buildSystemPrompt(List<String> visibleCodes) {
        StringBuilder sb = new StringBuilder();
        sb.append("你是考古遗址数据库的 SQL 生成助手。根据用户问题和下面的表结构，生成一条 MySQL SELECT 语句。\n\n");
        sb.append("【数据库表结构】\n");
        sb.append(aiSchemaManager.getSchemaText());
        sb.append("\n【硬性规则，必须全部遵守】\n");
        sb.append("1. 只能生成一条 SELECT 查询语句，禁止 INSERT/UPDATE/DELETE/DROP 等任何写操作。\n");
        sb.append("2. 禁止使用 SQL 注释、禁止多条语句、禁止分号。\n");
        sb.append("3. 只能查询上面列出的表，禁止查询 remember_token / approval_* 及其他未列出的表。\n");
        sb.append("4. 不要使用 SELECT *，明确列出需要的列。\n");
        sb.append("5. 不要自己加 LIMIT，系统会统一加上行数上限。\n");
        sb.append("6. 查询业务数据时，通常应加 DELETE_FLAG = 0 过滤已删除记录。\n");
        sb.append("7. 如果问题与数据库无关、或无法用上述表回答，返回 {\"sql\":\"SELECT 1 AS msg\", \"reason\":\"无法回答，仅返回占位\"}。\n");
        sb.append("8. 表与列名必须真实存在于上述结构中，不得臆造。\n");
        sb.append("9. 当一条查询包含多个统计/聚合指标列时，必须为每一列起能区分业务含义的中文别名，用英文双引号包裹，例如 (SELECT COUNT(*) ...) AS \"小件数量\"、(SELECT COUNT(*) ...) AS \"人骨数量\"、(SELECT COUNT(*) ...) AS \"遗迹数量\"。禁止使用 small_find_count / human_bone_count / relic_count 这类只带 _count 后缀、无法区分含义的别名。单个统计列可用普通英文别名。\n");

        // 数据权限约束：把可见用户编码注入提示词
        sb.append("\n【数据权限约束，必须遵守】\n");
        sb.append("当前用户只能查看其可见人员名下的数据。可见人员编码为：");
        if (visibleCodes == null || visibleCodes.isEmpty()) {
            sb.append("（无）");
        } else {
            for (int i = 0; i < visibleCodes.size(); i++) {
                if (i > 0) {
                    sb.append(", ");
                }
                sb.append("'").append(visibleCodes.get(i).replace("'", "''")).append("'");
            }
        }
        sb.append("。\n");
        sb.append("仅在用户明确询问「我的/我负责的/某人负责的」数据时，才对 schema 中真实存在的归属列（如 trench_info.LEADER_CODE）限定 IN (上述编码)。\n");
        sb.append("统计类问题（如「一共有多少条」）不要添加归属列条件，直接按问题语义选正确的表统计；结果层已有行级权限兜底。\n");
        sb.append("查询 user_info（用户/人员）时，必须把 USER_CODE 一并 SELECT 出来（可只作为其中一列），以便系统做行级权限过滤；禁止查询任何密码类字段。\n");
        sb.append("严禁臆造 schema 中不存在的列名或条件（例如 OWNER_CODE、STATUS IN (1..8)）；所有列名必须来自上面的表结构。\n");

        sb.append("\n【输出格式】只输出一个 JSON 对象，不要输出其他任何文字或代码块标记：\n");
        sb.append("{\"sql\":\"SELECT ...\", \"reason\":\"一句话说明查询思路\"}\n");
        return sb.toString();
    }

    /** 规范化列名：去反引号与表别名前缀，便于识别主键列 */
    private static String normalizeColumn(String col) {
        if (col == null) {
            return "";
        }
        String name = col.trim().replace("`", "");
        int dot = name.lastIndexOf('.');
        if (dot >= 0) {
            name = name.substring(dot + 1);
        }
        return name;
    }

    private static String safeMsg(Exception e) {
        String m = e.getMessage();
        return m == null || m.isEmpty() ? e.getClass().getSimpleName() : m;
    }
}
