package com.arch.nancheng.domain.ai;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 自然语言查库结果导出请求。
 * <p>前端把当前展示的列与数据行回传给后端生成 xlsx，避免重新调用大模型导致结果不一致。</p>
 */
public class AiExportReq implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 用户的原始问题（用于文件名与表头注释） */
    private String question;

    /** 结果列名（有序，数据库原始列名，作为数据行 key） */
    private List<String> columns = new ArrayList<String>();

    /** 中文表头（有序，与 columns 一一对应；缺省时回退到 columns） */
    private List<String> columnLabels = new ArrayList<String>();

    /** 数据行：列名 -> 值 */
    private List<Map<String, Object>> rows = new ArrayList<Map<String, Object>>();

    public String getQuestion() { return question; }
    public void setQuestion(String question) { this.question = question; }

    public List<String> getColumns() { return columns; }
    public void setColumns(List<String> columns) { this.columns = columns; }

    public List<String> getColumnLabels() { return columnLabels; }
    public void setColumnLabels(List<String> columnLabels) { this.columnLabels = columnLabels; }

    public List<Map<String, Object>> getRows() { return rows; }
    public void setRows(List<Map<String, Object>> rows) { this.rows = rows; }
}
