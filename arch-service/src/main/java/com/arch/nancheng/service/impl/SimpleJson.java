package com.arch.nancheng.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.HashMap;
import java.util.Map;

/**
 * 极简 JSON 对象工具：仅支持 Map&lt;String,String&gt; 的序列化与解析，供 DATA_JSON 使用。
 * 基于 Jackson（Spring Boot 自带）。
 */
public final class SimpleJson {
    private static final ObjectMapper MAPPER = new ObjectMapper();

    public static String write(Map<String, String> m) {
        if (m == null) return "{}";
        try {
            return MAPPER.writeValueAsString(m);
        } catch (Exception e) {
            return "{}";
        }
    }

    public static Map<String, String> read(String json) {
        if (json == null || json.trim().isEmpty() || "{}".equals(json.trim())) {
            return new HashMap<String, String>();
        }
        try {
            return MAPPER.readValue(json, new TypeReference<Map<String, String>>() {});
        } catch (Exception e) {
            return new HashMap<String, String>();
        }
    }

    private SimpleJson() {}
}
