package com.arch.nancheng.domain.ai;

import java.io.Serializable;

/**
 * 数据库字段Schema描述（供LLM生成SQL时参考）。
 */
public class AiSchemaColumn implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 表名 */
    private String table;

    /** 表中文说明 */
    private String tableComment;

    /** 列名 */
    private String column;

    /** 列类型 */
    private String type;

    /** 列中文说明 */
    private String comment;

    public AiSchemaColumn() {
    }

    public AiSchemaColumn(String table, String tableComment, String column, String type, String comment) {
        this.table = table;
        this.tableComment = tableComment;
        this.column = column;
        this.type = type;
        this.comment = comment;
    }

    public String getTable() {
        return table;
    }

    public void setTable(String table) {
        this.table = table;
    }

    public String getTableComment() {
        return tableComment;
    }

    public void setTableComment(String tableComment) {
        this.tableComment = tableComment;
    }

    public String getColumn() {
        return column;
    }

    public void setColumn(String column) {
        this.column = column;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getComment() {
        return comment;
    }

    public void setComment(String comment) {
        this.comment = comment;
    }
}
