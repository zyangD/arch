package com.arch.nancheng.common.config;

import com.arch.nancheng.common.constant.PageConstants;
import com.arch.nancheng.common.interceptor.LoginInterceptor;

import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.view.InternalResourceViewResolver;

/**
 * Web MVC 配置
 * <p>注册登录拦截器：除登录页（root/layuis/bolt 三处 home.html）、登录/登出接口、
 * 静态资源（layui 本地库、字体、js、favicon、/error）外，其余页面与接口均要求已登录。</p>
 * <p>另注册“无后缀页面”视图控制器：将 /index、/relic-list 等无后缀路径内部转发到对应的 .html
 * 静态资源，使客户端访问时无需书写 .html 后缀；地址栏保持无后缀（forward 不改变浏览器 URL）。</p>
 */
@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    /**
     * 登录拦截器（Spring Bean，内部依赖令牌 Manager 与用户 Service，须由容器注入）
     */
    @Autowired
    private LoginInterceptor loginInterceptor;

    /**
     * 应用上下文路径（如 /ncyz）。Spring 拦截器的路径匹配基于“含上下文的完整请求 URI”，
     * 因此排除项须统一前缀该上下文路径才能命中，否则未登录访问 /ncyz/home 等仍会被拦截返回 401。
     */
    @Value("${server.servlet.context-path:}")
    private String contextPath;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // 排除项同时登记“上下文无关 / 含上下文”两种形态，兼容不同版本的路径匹配策略
        List<String> excludes = new ArrayList<>();
        String[] bases = {
                // 登录页（三个版本目录 + 无后缀 /home），未登录可访问
                "/home.html", "/layuis/home.html", "/bolt/home.html", "/home",
                // 首次登录后的密码重置页，未登录（或会话失效）时由该页自身引导回登录页
                "/reset-password.html", "/reset-password",
                // 登录 / 登出接口
                "/user/login", "/user/logout",
                // 静态资源
                "/lib/**", "/layuis/lib/**", "/layuis/font/**", "/js/**", "/favicon.ico",
                // Spring 默认错误页
                "/error"
        };
        for (String b : bases) {
            excludes.add(b);
            if (contextPath != null && !contextPath.isEmpty()) {
                excludes.add(contextPath + b);
            }
        }
        registry.addInterceptor(loginInterceptor)
                .addPathPatterns("/**")
                .excludePathPatterns(excludes.toArray(new String[0]));
    }

    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        // 无后缀页面路径 -> 内部转发到对应 .html 静态资源（forward 不改变浏览器地址栏）
        for (String page : PageConstants.PAGES) {
            if ("/".equals(page)) {
                // 根路径转发到欢迎页
                registry.addViewController("/").setViewName("forward:/index.html");
            } else {
                registry.addViewController(page).setViewName("forward:" + page + ".html");
            }
        }
    }

    /**
     * 保底视图解析器：确保视图控制器使用的 {@code forward:/xxx.html} 前缀能被解析为内部转发。
     * Spring Boot 默认即会注册同名 Bean，此处显式声明以避免不同版本/配置下缺失导致转发失败。
     */
    @org.springframework.context.annotation.Bean
    public InternalResourceViewResolver internalResourceViewResolver() {
        return new InternalResourceViewResolver();
    }
}
