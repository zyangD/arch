package com.arch.nancheng.service.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.*;

/**
 * LLM 客户端：调用大模型把自然语言转成 SQL。
 * <p>支持两种 provider（配置切换）：</p>
 * <ul>
 *   <li>{@code ollama}：本地 Ollama，OpenAI 兼容 {@code /v1/chat/completions}，默认离线；</li>
 *   <li>{@code cloud}：云端 OpenAI 兼容接口（如 DeepSeek / 通义），需配置 api-key。</li>
 * </ul>
 * <p>强约束模型只输出 JSON：{"sql": "...", "reason": "..."}，便于结构化解析。</p>
 */
@Service
public class AiLlmClient {

    private static final Logger log = LoggerFactory.getLogger(AiLlmClient.class);

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final RestTemplate restTemplate = buildRestTemplate();

    @Value("${ai.llm.provider:ollama}")
    private String provider;

    @Value("${ai.llm.ollama.base-url:http://127.0.0.1:11434}")
    private String ollamaBaseUrl;

    @Value("${ai.llm.ollama.model:qwen2.5:3b-instruct}")
    private String ollamaModel;

    @Value("${ai.llm.cloud.base-url:}")
    private String cloudBaseUrl;

    @Value("${ai.llm.cloud.model:deepseek-chat}")
    private String cloudModel;

    @Value("${ai.llm.cloud.api-key:}")
    private String cloudApiKey;

    @Value("${ai.llm.timeout-ms:120000}")
    private int timeoutMs;

    /**
     * 调用 LLM 生成 SQL。
     *
     * @param systemPrompt 系统提示词（含 schema 与安全规则）
     * @param userPrompt   用户问题
     * @return 模型返回的 SQL 文本
     */
    public String generateSql(String systemPrompt, String userPrompt) {
        if ("cloud".equalsIgnoreCase(provider)) {
            return callCloud(systemPrompt, userPrompt);
        }
        return callOllama(systemPrompt, userPrompt);
    }

    /** 当前 provider 展示名 */
    public String providerName() {
        if ("cloud".equalsIgnoreCase(provider)) {
            return "云端 " + cloudModel;
        }
        return "本地 Ollama " + ollamaModel;
    }

    private String callOllama(String systemPrompt, String userPrompt) {
        String url = trimTrailingSlash(ollamaBaseUrl) + "/v1/chat/completions";
        Map<String, Object> body = chatBody(ollamaModel, systemPrompt, userPrompt);
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            ResponseEntity<String> resp = restTemplate.exchange(url, HttpMethod.POST,
                    new HttpEntity<Map<String, Object>>(body, headers), String.class);
            return extractSql(resp.getBody());
        } catch (Exception e) {
            log.error("调用本地 Ollama 失败: {}", e.getMessage());
            throw new IllegalStateException("本地大模型调用失败，请确认 Ollama 已启动且模型已拉取（地址 " + url + "）", e);
        }
    }

    private String callCloud(String systemPrompt, String userPrompt) {
        if (cloudBaseUrl == null || cloudBaseUrl.trim().isEmpty()) {
            throw new IllegalStateException("云端模型未配置 base-url");
        }
        String url = trimTrailingSlash(cloudBaseUrl);
        if (!url.endsWith("/chat/completions")) {
            url = url + "/chat/completions";
        }
        Map<String, Object> body = chatBody(cloudModel, systemPrompt, userPrompt);
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.setBearerAuth(cloudApiKey == null ? "" : cloudApiKey);
            ResponseEntity<String> resp = restTemplate.exchange(url, HttpMethod.POST,
                    new HttpEntity<Map<String, Object>>(body, headers), String.class);
            return extractSql(resp.getBody());
        } catch (Exception e) {
            log.error("调用云端 LLM 失败: {}", e.getMessage());
            throw new IllegalStateException("云端大模型调用失败: " + e.getMessage(), e);
        }
    }

    private Map<String, Object> chatBody(String model, String systemPrompt, String userPrompt) {
        Map<String, Object> body = new LinkedHashMap<String, Object>();
        body.put("model", model);
        body.put("temperature", 0);
        body.put("stream", false);
        List<Map<String, String>> messages = new ArrayList<Map<String, String>>();
        messages.add(message("system", systemPrompt));
        messages.add(message("user", userPrompt));
        body.put("messages", messages);
        return body;
    }

    private Map<String, String> message(String role, String content) {
        Map<String, String> m = new LinkedHashMap<String, String>();
        m.put("role", role);
        m.put("content", content);
        return m;
    }

    /**
     * 从 OpenAI 兼容响应中解析 SQL。优先解析 JSON 结构，容错提取代码块中的 SELECT。
     */
    private String extractSql(String responseBody) {
        if (responseBody == null || responseBody.trim().isEmpty()) {
            throw new IllegalStateException("LLM 返回为空");
        }
        try {
            JsonNode root = objectMapper.readTree(responseBody);
            JsonNode contentNode = root.path("choices").path(0).path("message").path("content");
            String content = contentNode.asText();
            if (content == null || content.trim().isEmpty()) {
                content = root.path("message").path("content").asText();
            }
            if (content == null || content.trim().isEmpty()) {
                throw new IllegalStateException("LLM 响应无 content");
            }
            // 尝试把 content 当 JSON 解析，取 sql 字段
            String cleaned = content.trim().replaceAll("^```(?:json)?\\s*", "").replaceAll("\\s*```$", "").trim();
            try {
                JsonNode obj = objectMapper.readTree(cleaned);
                if (obj.has("sql")) {
                    return obj.get("sql").asText();
                }
                if (obj.hasNonNull("SQL")) {
                    return obj.get("SQL").asText();
                }
            } catch (Exception ignore) {
                // content 不是 JSON，退化用原文
            }
            return cleaned;
        } catch (IllegalStateException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("解析 LLM 响应失败: " + e.getMessage(), e);
        }
    }

    private RestTemplate buildRestTemplate() {
        org.springframework.http.client.SimpleClientHttpRequestFactory f =
                new org.springframework.http.client.SimpleClientHttpRequestFactory();
        f.setConnectTimeout(10000);
        f.setReadTimeout(timeoutMs > 0 ? timeoutMs : 120000);
        return new RestTemplate(f);
    }

    private static String trimTrailingSlash(String s) {
        return s != null && s.endsWith("/") ? s.substring(0, s.length() - 1) : s;
    }
}
