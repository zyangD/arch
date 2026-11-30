package com.arch.nancheng.common.config;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.deser.std.StdDeserializer;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * 宽松 LocalDateTime 反序列化器。
 * <p>绘图登记 drawingTime、摄影登记 shootTime、RTK数据 recordTime 等时间字段在页面上仅录入「年月日」
 * （yyyy-MM-dd），后端解析为当日 00:00:00；同时兼容带时分秒的 ISO 字符串，避免 Jackson 默认
 * LocalDateTimeDeserializer 因缺少时分秒而解析失败（HTTP 400）。</p>
 */
public class FlexibleLocalDateTimeDeserializer extends StdDeserializer<LocalDateTime> {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ISO_LOCAL_DATE;
    private static final DateTimeFormatter DATE_TIME_FMT = DateTimeFormatter.ISO_LOCAL_DATE_TIME;

    public FlexibleLocalDateTimeDeserializer() {
        super(LocalDateTime.class);
    }

    @Override
    public LocalDateTime deserialize(JsonParser p, DeserializationContext ctxt) throws IOException {
        String s = p.getValueAsString();
        if (s == null) {
            return null;
        }
        s = s.trim();
        if (s.isEmpty()) {
            return null;
        }
        // 优先按带时分秒解析；失败再按纯日期解析为当日 00:00:00
        try {
            return LocalDateTime.parse(s, DATE_TIME_FMT);
        } catch (DateTimeParseException e1) {
            try {
                return LocalDate.parse(s, DATE_FMT).atStartOfDay();
            } catch (DateTimeParseException e2) {
                throw new IOException("无法解析日期时间: " + s, e2);
            }
        }
    }
}
