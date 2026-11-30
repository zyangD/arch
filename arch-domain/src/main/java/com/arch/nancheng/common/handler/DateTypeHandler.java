package com.arch.nancheng.common.handler;

import org.apache.ibatis.type.BaseTypeHandler;
import org.apache.ibatis.type.JdbcType;
import org.apache.ibatis.type.MappedTypes;

import java.sql.CallableStatement;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.Date;

/**
 * 自定义 java.util.Date 类型处理器。
 *
 * <p>问题背景同 {@link LocalDateTimeTypeHandler}：本项目使用 Druid 1.1.10，其对
 * {@link java.sql.ResultSet} 的代理未实现 {@code getObject(int, Class)}。本项目统一通过
 * {@code getTimestamp()}/{@code setTimestamp()}（Druid 代理已正确实现）完成 java.util.Date 与
 * JDBC datetime 的双向互转，规避上述兼容性缺陷。</p>
 *
 * <p>实体类（DO）的 createTime / updateTime 等审计字段改用 {@code java.util.Date} 后，在字段上通过
 * {@code @TableField(typeHandler = DateTypeHandler.class)}（配合 {@code @TableName(autoResultMap = true)}）
 * 显式声明本处理器，即“用注解实现数据库字段的类型转换”。即使不写该注解，MyBatis 对 java.util.Date 也有内建的
 * DateTypeHandler 且同样基于 getTimestamp，因此天然 Druid 安全；此处保留显式注解以便语义清晰、可控。</p>
 */
@MappedTypes(Date.class)
public class DateTypeHandler extends BaseTypeHandler<Date> {

    @Override
    public void setNonNullParameter(PreparedStatement ps, int i, Date parameter, JdbcType jdbcType) throws SQLException {
        ps.setTimestamp(i, new Timestamp(parameter.getTime()));
    }

    @Override
    public Date getNullableResult(ResultSet rs, String columnName) throws SQLException {
        Timestamp ts = rs.getTimestamp(columnName);
        return ts == null ? null : new Date(ts.getTime());
    }

    @Override
    public Date getNullableResult(ResultSet rs, int columnIndex) throws SQLException {
        Timestamp ts = rs.getTimestamp(columnIndex);
        return ts == null ? null : new Date(ts.getTime());
    }

    @Override
    public Date getNullableResult(CallableStatement cs, int columnIndex) throws SQLException {
        Timestamp ts = cs.getTimestamp(columnIndex);
        return ts == null ? null : new Date(ts.getTime());
    }
}
