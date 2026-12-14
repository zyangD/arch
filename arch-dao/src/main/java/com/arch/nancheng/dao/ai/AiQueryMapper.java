package com.arch.nancheng.dao.ai;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * AI 查库专用 DAO。
 * <p>与业务 Mapper 体系隔离：本 DAO 使用 {@link JdbcTemplate} 执行经过安全校验的只读 SQL，
 * 并将结果保留为「列名 -> 值」的有序 Map（保持 SELECT 列顺序），便于前端表格直接渲染。</p>
 * <p>安全边界不在本类：调用方（AiSqlGuard + AiQueryService）必须保证传入的 SQL 为
 * 单条 SELECT、已注入权限条件、已加 LIMIT。本类仅负责执行与结果规整。</p>
 */
@Repository
public class AiQueryMapper {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    /**
     * 执行只读查询，返回保持列顺序的结果集。
     *
     * @param sql 已通过安全校验的 SELECT 语句
     * @param maxRows 最多返回行数（用于兜底截断）
     * @return 结果集，每个元素为有序 Map
     */
    public List<Map<String, Object>> query(String sql, final int maxRows) {
        List<Map<String, Object>> raw = jdbcTemplate.query(sql, rs -> {
            List<Map<String, Object>> rows = new ArrayList<Map<String, Object>>();
            int cols = rs.getMetaData().getColumnCount();
            while (rs.next() && rows.size() < maxRows) {
                Map<String, Object> row = new LinkedHashMap<String, Object>();
                for (int i = 1; i <= cols; i++) {
                    String label = rs.getMetaData().getColumnLabel(i);
                    Object value = rs.getObject(i);
                    // byte[]（如 BLOB）与日期转字符串，避免序列化成 Base64/时间戳数组
                    if (value instanceof byte[]) {
                        value = "[BLOB]";
                    }
                    row.put(label, value);
                }
                rows.add(row);
            }
            return rows;
        });
        return raw;
    }

    /**
     * 读取当前数据库的表结构字典（表名、列名、类型、中文注释）。
     * <p>仅返回白名单业务表，排除 user_info 的密码列，避免敏感字段泄露给 LLM。</p>
     *
     * @param allowedTables 允许暴露给 LLM 的表名集合
     * @return 每行含 TABLE_NAME / TABLE_COMMENT / COLUMN_NAME / DATA_TYPE / COLUMN_COMMENT
     */
    public List<Map<String, Object>> loadSchema(List<String> allowedTables) {
        if (allowedTables == null || allowedTables.isEmpty()) {
            return new ArrayList<Map<String, Object>>();
        }
        StringBuilder in = new StringBuilder();
        for (int i = 0; i < allowedTables.size(); i++) {
            if (i > 0) {
                in.append(',');
            }
            in.append('\'').append(allowedTables.get(i).replace("'", "''")).append('\'');
        }
        // 注意：MySQL 5.6 中表注释在 information_schema.TABLES.TABLE_COMMENT，
        // 列注释在 information_schema.COLUMNS.COLUMN_COMMENT，需 JOIN 两张元数据表。
        String sql = "SELECT c.TABLE_NAME AS TABLE_NAME, t.TABLE_COMMENT AS TABLE_COMMENT, "
                + "c.COLUMN_NAME AS COLUMN_NAME, c.DATA_TYPE AS DATA_TYPE, c.COLUMN_COMMENT AS COLUMN_COMMENT "
                + "FROM information_schema.COLUMNS c "
                + "JOIN information_schema.TABLES t "
                + "  ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME "
                + "WHERE c.TABLE_SCHEMA = DATABASE() AND c.TABLE_NAME IN (" + in + ") "
                + "AND c.COLUMN_NAME NOT IN ('PASSWORD','PWD','PASSWD','USER_PASSWORD','SALT','TOKEN','REMEMBER_TOKEN') "
                + "ORDER BY c.TABLE_NAME, c.ORDINAL_POSITION";
        return jdbcTemplate.queryForList(sql);
    }
}
