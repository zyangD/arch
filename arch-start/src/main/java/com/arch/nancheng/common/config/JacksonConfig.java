package com.arch.nancheng.common.config;

import com.fasterxml.jackson.databind.Module;
import com.fasterxml.jackson.databind.module.SimpleModule;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.LocalDateTime;

/**
 * Jackson 全局配置。
 * <p>注册宽松 LocalDateTime 反序列化器（{@link FlexibleLocalDateTimeDeserializer}），使前后端约定
 * 的「仅年月日」时间字段可被正确解析为当日 00:00:00，修复绘图/摄影/RTK 登记保存时日期解析失败的问题。</p>
 */
@Configuration
public class JacksonConfig {

    @Bean
    public Module flexibleLocalDateTimeModule() {
        SimpleModule module = new SimpleModule();
        module.addDeserializer(LocalDateTime.class, new FlexibleLocalDateTimeDeserializer());
        return module;
    }
}
