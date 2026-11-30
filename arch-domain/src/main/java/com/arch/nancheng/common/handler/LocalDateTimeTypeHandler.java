package com.arch.nancheng.common.handler;

import org.apache.ibatis.type.BaseTypeHandler;
import org.apache.ibatis.type.JdbcType;
import org.apache.ibatis.type.MappedTypes;

import java.sql.CallableStatement;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;

/**
 * 自定义 LocalDateTime 类型处理器。
 *
 * <p>问题背景：本项目使用 Druid 1.1.10 连接池，其对 {@link java.sql.ResultSet} 做了代理，
 * 而该版本的代理实现未重写 {@code ResultSet.getObject(int, Class)} 方法。MyBatis-Plus 默认的
 * LocalDateTimeTypeHandler 正是通过该方法读取 datetime 列，于是抛出
 * {@code java.sql.SQLFeatureNotSupportedException}（"Error attempting to get column 'CREATE_TIME' from result set"）。
 * 之前 trench_info 表为空，查询不触发行映射故未暴露；插入测试数据后该缺陷即被触发。</p>
 *
 * <p>本处理器改用 {@code getTimestamp()}/{@code setTimestamp()}（Druid 代理已正确实现）完成
 * LocalDateTime 与 JDBC 的互转，规避上述兼容性缺陷，同时保持所有实体类继续使用 Java 8 的
 * {@code LocalDateTime} 类型，无需改动任何 DO / VO 字段定义。</p>
 */
@MappedTypes(LocalDateTime.class)
public class LocalDateTimeTypeHandler extends BaseTypeHandler<LocalDateTime> {

    @Override
    public void setNonNullParameter(PreparedStatement ps, int i, LocalDateTime parameter, JdbcType jdbcType) throws SQLException {
        ps.setTimestamp(i, Timestamp.valueOf(parameter));
    }

    @Override
    public LocalDateTime getNullableResult(ResultSet rs, String columnName) throws SQLException {
        Timestamp ts = rs.getTimestamp(columnName);
        return ts == null ? null : ts.toLocalDateTime();
    }

    @Override
    public LocalDateTime getNullableResult(ResultSet rs, int columnIndex) throws SQLException {
        Timestamp ts = rs.getTimestamp(columnIndex);
        return ts == null ? null : ts.toLocalDateTime();
    }

    @Override
    public LocalDateTime getNullableResult(CallableStatement cs, int columnIndex) throws SQLException {
        Timestamp ts = cs.getTimestamp(columnIndex);
        return ts == null ? null : ts.toLocalDateTime();
    }
}
