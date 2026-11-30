package com.arch.nancheng.common.filters;

import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.web.filter.OncePerRequestFilter;

import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;

@Slf4j
public class RequestFilter extends OncePerRequestFilter {
    @Override
    protected void doFilterInternal(HttpServletRequest httpServletRequest, HttpServletResponse httpServletResponse, FilterChain filterChain) throws ServletException, IOException {
        try {
            String threadId = String.format("%s_%s", System.currentTimeMillis(), Thread.currentThread().getId());
            MDC.put("THREAD_ID", threadId);
            filterChain.doFilter(httpServletRequest, httpServletResponse);
        } finally {
            MDC.remove("THREAD_ID");
        }
    }
}
