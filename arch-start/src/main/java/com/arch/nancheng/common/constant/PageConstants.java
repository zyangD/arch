package com.arch.nancheng.common.constant;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * 页面路径常量
 * <p>集中登记系统所有“页面”的无后缀访问路径，供登录拦截器与缓存过滤器判定请求是否属于页面，
 * 避免与后台接口（如 /user/login、/overview/stats）混淆。配合 {@code WebMvcConfig} 的视图控制器，
 * 这些无后缀路径会被内部转发到对应的 .html 静态资源，使客户端无需在地址栏书写 .html 后缀。</p>
 */
public final class PageConstants {

    /**
     * 无后缀页面路径集合（含根路径、登录页、密码重置页与各业务页）。
     * 与 {@code WebMvcConfig#addViewControllers} 登记的转发路径保持一致。
     */
    public static final Set<String> PAGES = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "/",
            "/index",
            "/dashboard",
            "/home",
            "/reset-password",
            "/excavation-list",
            "/stratum-list",
            "/stratum-edit",
            "/relic-list",
            "/diary-management",
            "/diary-create",
            "/student-management",
            "/user-org",
            "/square-edit",
            "/relic-edit",
            "/diary-edit",
            "/ai-workbench",
            "/message-center",
            "/trench-report"
    )));

    private PageConstants() {
    }

    /**
     * 判断请求 URI 是否为“页面”请求（需要登录拦截与禁用缓存）：
     * 以 .html 结尾、根路径、或命中无后缀页面集合均视为页面。
     *
     * @param uri 请求 URI（不含 query）
     * @return 是否为页面请求
     */
    public static boolean isPagePath(String uri) {
        if (uri == null) {
            return false;
        }
        if (uri.endsWith(".html") || "/".equals(uri) || uri.isEmpty()) {
            return true;
        }
        return PAGES.contains(uri);
    }
}
