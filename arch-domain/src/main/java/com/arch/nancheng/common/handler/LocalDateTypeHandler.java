package com.arch.nancheng.common.handler;

import org.apache.ibatis.type.BaseTypeHandler;
import org.apache.ibatis.type.JdbcType;
import org.apache.ibatis.type.MappedTypes;

import java.sql.CallableStatement;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;

/**
 * 自定义 LocalDate 类型处理器。
 *
 * <p>问题背景同 {@link LocalDateTimeTypeHandler}：本项目使用 Druid 1.1.10，其对 {@link java.sql.ResultSet}
 * 的代理未实现 {@code getObject(int, Class)}；MyBatis 内建的 LocalDateTypeHandler 正是通过该方法读取
 * date 列，于是抛出 {@code java.sql.SQLFeatureNotSupportedException}。</p>
 *
 * <p>受影响字段为登记表中的日期列，如 {@code trench_register.START_DATE}/{@code END_DATE}、
 * {@code trench_small_find_register.RECORD_DATE}（对应 DO 的 {@code java.time.LocalDate} 字段）。
 * 此前相关表为空，查询不触发行映射故未暴露；一旦登记表存在任意一行，
 * {@code selectDetailByTrenchCode} 等详情查询即整体失败。本处理器改用
 * {@code getDate()}/{@code setDate()}（Druid 代理已正确实现）完成 LocalDate 与 JDBC date 的双向互转，
 * 规避该兼容性缺陷，DO / VO 字段类型保持不变。</p>
 */
@MappedTypes(LocalDate.class)
public class LocalDateTypeHandler extends BaseTypeHandler<LocalDate> {

    @Override
    public void setNonNullParameter(PreparedStatement ps, int i, LocalDate parameter, JdbcType jdbcType) throws SQLException {
        ps.setDate(i, Date.valueOf(parameter));
    }

    @Override
    public LocalDate getNullableResult(ResultSet rs, String columnName) throws SQLException {
        Date d = rs.getDate(columnName);
        return d == null ? null : d.toLocalDate();
    }

    @Override
    public LocalDate getNullableResult(ResultSet rs, int columnIndex) throws SQLException {
        Date d = rs.getDate(columnIndex);
        return d == null ? null : d.toLocalDate();
    }

    @Override
    public LocalDate getNullableResult(CallableStatement cs, int columnIndex) throws SQLException {
        Date d = cs.getDate(columnIndex);
        return d == null ? null : d.toLocalDate();
    }
}
