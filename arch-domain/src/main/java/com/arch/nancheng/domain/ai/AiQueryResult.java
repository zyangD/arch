package com.arch.nancheng.domain.ai;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 自然语言查库结果。
 * <p>面向前端展示：包含最终执行的 SQL、列名、数据行，以及一行摘要说明。</p>
 */
public class AiQueryResult implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 用户原始问题 */
    private String question;

    /** LLM 生成并经安全校验后实际执行的 SQL */
    private String sql;

    /** 结果列名（有序，数据库原始列名，作为数据行 key） */
    private List<String> columns = new ArrayList<String>();

    /** 结果列名的中文显示名（有序，与 columns 一一对应；供表头展示与 Excel 导出） */
    private List<String> columnLabels = new ArrayList<String>();

    /** 数据行：列名 -> 值（保持 SQL SELECT 顺序） */
    private List<Map<String, Object>> rows = new ArrayList<Map<String, Object>>();

    /** 返回行数 */
    private int rowCount;

    /** 是否因行数上限被截断 */
    private boolean truncated;

    /** 结果自然语言摘要（由后端基于结果集生成，不编造数值） */
    private String summary;

    /** 本次查询耗时（毫秒） */
    private long costMs;

    public String getQuestion() {
        return question;
    }

    public void setQuestion(String question) {
        this.question = question;
    }

    public String getSql() {
        return sql;
    }

    public void setSql(String sql) {
        this.sql = sql;
    }

    public List<String> getColumns() {
        return columns;
    }

    public void setColumns(List<String> columns) {
        this.columns = columns;
    }

    public List<String> getColumnLabels() {
        return columnLabels;
    }

    public void setColumnLabels(List<String> columnLabels) {
        this.columnLabels = columnLabels;
    }

    public List<Map<String, Object>> getRows() {
        return rows;
    }

    public void setRows(List<Map<String, Object>> rows) {
        this.rows = rows;
    }

    public int getRowCount() {
        return rowCount;
    }

    public void setRowCount(int rowCount) {
        this.rowCount = rowCount;
    }

    public boolean isTruncated() {
        return truncated;
    }

    public void setTruncated(boolean truncated) {
        this.truncated = truncated;
    }

    public String getSummary() {
        return summary;
    }

    public void setSummary(String summary) {
        this.summary = summary;
    }

    public long getCostMs() {
        return costMs;
    }

    public void setCostMs(long costMs) {
        this.costMs = costMs;
    }
}
