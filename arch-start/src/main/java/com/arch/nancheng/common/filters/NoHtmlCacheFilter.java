package com.arch.nancheng.common.filters;

import com.arch.nancheng.common.constant.PageConstants;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * 禁止浏览器缓存 HTML 页面（.html 及根路径 /）。
 * <p>背景：Spring Boot 对静态资源默认不输出 Cache-Control 头，浏览器会对这类页面做
 * “启发式缓存”（保鲜期约 (now - Last-Modified) * 0.1）。在保鲜期内，用户在地址栏直接
 * 回车打开受保护页面时，浏览器从本地缓存读取、根本不请求服务器，于是 LoginInterceptor
 * 的登录拦截被绕过——表现为“注销后仍能直接打开 index.html（欢迎页）”。</p>
 * <p>本过滤器仅为 .html / 根路径响应添加 no-store 等禁用缓存头，强制每次导航都打到服务器，
 * 让拦截器真正生效；.js/.css 等静态库文件不受影响，仍可正常缓存。</p>
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class NoHtmlCacheFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        // 请求 URI 含上下文路径（如 /ncyz），判定页面须基于“去上下文后的相对路径”
        String fullUri = request.getRequestURI();
        String uri = fullUri;
        String ctx = request.getContextPath();
        if (ctx != null && !ctx.isEmpty() && uri.startsWith(ctx)) {
            uri = uri.substring(ctx.length());
        }
        if (uri != null && PageConstants.isPagePath(uri)) {
            response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate, max-age=0");
            response.setHeader("Pragma", "no-cache");
            response.setDateHeader("Expires", 0);
        }
        filterChain.doFilter(request, response);
    }
}
