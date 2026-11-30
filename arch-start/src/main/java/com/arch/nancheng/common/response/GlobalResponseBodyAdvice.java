package com.arch.nancheng.common.response;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.MethodParameter;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;

@Slf4j
@RestControllerAdvice
public class GlobalResponseBodyAdvice implements ResponseBodyAdvice<Object> {
    @Autowired
    private ObjectMapper objectMapper;

    // 此处可以通过判断决定哪些响应需要包装
    @Override
    public boolean supports(MethodParameter returnType, Class<? extends HttpMessageConverter<?>> converterType) {
        // 文件下载等二进制响应（返回 byte[] 或 ResponseEntity<byte[]>）不可包装，
        // 否则会破坏二进制流并导致 ClassCastException（Result 无法转换为 byte[]）
        if (byte[].class.equals(returnType.getParameterType())) {
            return false;
        }
        if (org.springframework.http.ResponseEntity.class.isAssignableFrom(returnType.getParameterType())) {
            return false;
        }
        return true;
    }

    @SneakyThrows
    @Override
    public Object beforeBodyWrite(Object body, MethodParameter returnType, MediaType selectedContentType, Class<? extends HttpMessageConverter<?>> selectedConverterType, ServerHttpRequest request, ServerHttpResponse response) {
        if (body == null) {
            return null;
        }
        // 已经是统一响应结构 / 分页结构，原样返回
        if (body instanceof Result<?> || body instanceof PageResult<?>) {
            return body;
        }
        // 二进制与文件流响应（byte[]、InputStream、Resource 等）绝不可包装成 Result：
        // 响应的 Content-Type 已由控制器预设（如 application/zip），若返回 Result，
        // 消息转换器找不到能按该 Content-Type 写出 Result 的转换器，
        // 会抛出 "No converter for [class ...Result] with preset Content-Type 'application/zip'"。
        if (body instanceof byte[] || body instanceof Resource
                || body instanceof java.io.InputStream || body instanceof java.io.OutputStream) {
            return body;
        }
        // 兜底：响应 Content-Type 已预设且明显不是 JSON / 纯文本 / 文件流 / multipart 时，
        // 一律不包装，交由原转换器按预设类型写出，避免 Result 与预设 Content-Type 冲突
        if (!isWrappableContentType(selectedContentType)) {
            return body;
        }
        if (body instanceof String) {
            return objectMapper.writeValueAsString(Result.success(body));
        }
        return Result.success(body);
    }

    /**
     * 判断该 Content-Type 下是否可以安全地把返回值包装为 {@link Result}。
     *
     * <p>只有 JSON 与文本类响应可安全包装；application/zip、application/octet-stream、
     * 图片 / 音视频等二进制类型必须放行，否则会触发
     * "No converter for [class ...Result] with preset Content-Type 'xxx'"。</p>
     *
     * @param contentType 控制器预设的响应类型（可能为 null，交由 Spring 默认协商）
     * @return true 表示允许包装为 Result
     */
    private boolean isWrappableContentType(MediaType contentType) {
        if (contentType == null || contentType.isWildcardType() || contentType.isWildcardSubtype()) {
            return true;
        }
        if (MediaType.APPLICATION_JSON.isCompatibleWith(contentType)) {
            return true;
        }
        String type = contentType.getType() == null ? "" : contentType.getType().toLowerCase();
        String subtype = contentType.getSubtype() == null ? "" : contentType.getSubtype().toLowerCase();
        // text/* 与 json/* 家族（含 text/html、application/x-json 等）允许包装
        return "text".equals(type) || "json".equals(type) || "json".equals(subtype) || "x-json".equals(subtype);
    }
}
