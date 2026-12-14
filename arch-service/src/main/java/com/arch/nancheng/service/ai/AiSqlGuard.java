package com.arch.nancheng.service.ai;

import com.arch.nancheng.manager.ai.AiSchemaManager;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * SQL 安全护栏（参照 SuperSQL 的「LLM 生成 SQL + 校验后执行」路线）。
 * <p>LLM 负责把自然语言转成 SQL，但生成的 SQL 绝不直接执行——必须逐条通过本护栏：
 * 仅允许单条 SELECT、禁止多语句、禁止危险函数与注释、表名必须在白名单、强制 LIMIT。
 * 任何一项不通过即拒绝执行，从源头堵住越权与注入。</p>
 */
@Service
public class AiSqlGuard {

    @Autowired
    private AiSchemaManager aiSchemaManager;

    /** 默认与最大返回行数 */
    public static final int DEFAULT_LIMIT = 100;
    public static final int MAX_LIMIT = 500;

    /** 允许出现在 FROM / JOIN 后的表名提取 */
    private static final Pattern TABLE_REF = Pattern.compile(
            "(?:from|join)\\s+`?([a-zA-Z_][a-zA-Z0-9_]*)`?", Pattern.CASE_INSENSITIVE);

    /** 行内注释 / 块注释 */
    private static final Pattern LINE_COMMENT = Pattern.compile("(--[^\\n]*|#[^\\n]*)");
    private static final Pattern BLOCK_COMMENT = Pattern.compile("/\\*.*?\\*/", Pattern.DOTALL);

    /** 危险关键字（作为独立单词出现，大小写不敏感） */
    private static final Pattern DANGEROUS = Pattern.compile(
            "\\b(insert|update|delete|drop|alter|create|truncate|rename|replace|grant|revoke|"
                    + "call|execute|exec|set|use|lock|unlock|commit|rollback|start\\s+transaction|"
                    + "load_file|outfile|dumpfile|into\\s+outfile|benchmark|sleep|"
                    + "information_schema|performance_schema|mysql|sys)\\b",
            Pattern.CASE_INSENSITIVE);

    /** 敏感列（禁止出现在任何查询中，防止账号密码类信息泄露） */
    private static final Pattern SENSITIVE_COLUMN = Pattern.compile(
            "\\b(USER_PASSWORD|PASSWORD|PWD|PASSWD|SALT|REMEMBER_TOKEN)\\b",
            Pattern.CASE_INSENSITIVE);

    /** 已有的 LIMIT n / LIMIT n,m */
    private static final Pattern LIMIT_CLAUSE = Pattern.compile("\\blimit\\s+\\d+(\\s*,\\s*\\d+)?\\b", Pattern.CASE_INSENSITIVE);

    /**
     * 校验并加固 SQL。
     *
     * @param sql LLM 生成的原始 SQL
     * @return 通过校验、已强制 LIMIT 的 SQL 与最终行数上限
     * @throws SecurityException 校验不通过
     */
    public Result validate(String sql) {
        if (sql == null || sql.trim().isEmpty()) {
            throw new SecurityException("SQL 为空");
        }
        String s = sql.trim();
        // 去掉代码块围栏
        s = s.replaceAll("^```(?:sql)?\\s*", "").replaceAll("\\s*```$", "").trim();
        // 去掉结尾分号
        while (s.endsWith(";")) {
            s = s.substring(0, s.length() - 1).trim();
        }
        if (s.isEmpty()) {
            throw new SecurityException("SQL 为空");
        }
        // 不允许残留分号（多语句）
        if (s.indexOf(';') >= 0) {
            throw new SecurityException("禁止执行多条 SQL 语句");
        }
        // 禁止注释（防止绕过检测）
        if (LINE_COMMENT.matcher(s).find() || BLOCK_COMMENT.matcher(s).find()) {
            throw new SecurityException("SQL 中不允许出现注释");
        }
        // 必须以 SELECT 开头
        if (!s.toLowerCase(Locale.ROOT).startsWith("select")) {
            throw new SecurityException("仅允许执行 SELECT 查询语句");
        }
        // 危险关键字
        Matcher dm = DANGEROUS.matcher(s);
        if (dm.find()) {
            throw new SecurityException("SQL 含被禁止的关键字或函数: " + dm.group().toUpperCase(Locale.ROOT));
        }
        // 敏感列拦截（含大小写变体与反引号包裹）
        String checkCols = s.replace("`", " ");
        if (SENSITIVE_COLUMN.matcher(checkCols).find()) {
            throw new SecurityException("禁止查询密码/令牌等敏感字段");
        }
        // 表名白名单
        Matcher tm = TABLE_REF.matcher(s);
        while (tm.find()) {
            String table = tm.group(1).toLowerCase(Locale.ROOT);
            if (!aiSchemaManager.isTableAllowed(table)) {
                throw new SecurityException("不允许查询表: " + table);
            }
        }
        // 强制 LIMIT
        int limit = DEFAULT_LIMIT;
        Matcher lm = LIMIT_CLAUSE.matcher(s);
        if (lm.find()) {
            // 解析 limit n 或 limit n,m 中的上限值
            String clause = lm.group();
            String[] parts = clause.replaceAll("(?i)limit\\s+", "").split("\\s*,\\s*");
            try {
                int declared = Integer.parseInt(parts[parts.length - 1].trim());
                limit = Math.min(Math.max(declared, 1), MAX_LIMIT);
            } catch (NumberFormatException e) {
                limit = DEFAULT_LIMIT;
            }
            s = lm.replaceFirst("LIMIT " + limit);
        } else {
            s = s + " LIMIT " + limit;
        }
        return new Result(s, limit);
    }

    /** 校验结果 */
    public static class Result {
        private final String sql;
        private final int limit;

        Result(String sql, int limit) {
            this.sql = sql;
            this.limit = limit;
        }

        public String getSql() {
            return sql;
        }

        public int getLimit() {
            return limit;
        }
    }
}
