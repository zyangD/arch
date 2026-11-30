package com.arch.nancheng.common.interceptor;

import com.arch.nancheng.common.constant.PageConstants;
import com.arch.nancheng.domain.user.UserInfoDO;
import com.arch.nancheng.manager.RememberTokenManager;
import com.arch.nancheng.service.UserInfoService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.net.URLEncoder;

/**
 * 登录拦截器
 * <p>系统所有页面与接口均要求已登录（Session 中存在属性 "user"）：</p>
 * <ul>
 *   <li>已登录直接放行；</li>
 *   <li>未登录但携带有效“记住我”令牌（HttpOnly Cookie）时，自动凭令牌重建会话后放行，密码不落本地；</li>
 *   <li>未登录访问 *.html 页面：302 跳转到登录页 /home.html，并携带 redirect 参数记录原目标页面；</li>
 *   <li>未登录调用后台接口：返回 401 与 JSON 错误信息（避免 fetch 跟随 302 拿到 HTML）。</li>
 * </ul>
 */
@Component
public class LoginInterceptor implements HandlerInterceptor {

    /**
     * Session 中保存登录用户的属性名，与 UserController#login 保持一致
     */
    public static final String SESSION_USER_KEY = "user";

    /**
     * 记住我令牌在浏览器 Cookie 中的名称，与 UserController#REMEMBER_COOKIE_NAME 保持一致
     */
    public static final String REMEMBER_COOKIE_NAME = "nanchenRemember";

    /**
     * 记住我令牌 Manager，负责令牌校验
     */
    @Autowired
    private RememberTokenManager rememberTokenManager;

    /**
     * 用户 Service，用于凭令牌中的用户编号取回用户记录
     */
    @Autowired
    private UserInfoService userInfoService;

    /**
     * 令牌有效期（天），仅用于保持与后端签发逻辑一致（当前自动登录不依赖此值）
     */
    @Value("${nanchen.remember.token-valid-days:30}")
    private int tokenValidDays;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        // 1. 已登录直接放行
        Object user = sessionUser(request);
        if (user != null) {
            return true;
        }

        // 2. 记住我：凭 HttpOnly 令牌自动重建会话（密码不落本地）
        String token = readRememberCookie(request);
        if (token != null) {
            String userCode = rememberTokenManager.validateToken(token);
            if (userCode != null) {
                UserInfoDO u = userInfoService.selectByUserCode(userCode);
                if (u != null) {
                    // 与登录保持一致：剔除密码字段后存入 Session
                    u.setUserPassword(null);
                    request.getSession().setAttribute(SESSION_USER_KEY, u);
                    return true;
                }
            }
        }

        // 请求 URI 含上下文路径（如 /ncyz），页面判定与回跳地址须基于“去上下文后的相对路径”
        String ctx = request.getContextPath();
        String fullUri = request.getRequestURI();
        String uri = fullUri;
        if (ctx != null && !ctx.isEmpty() && uri.startsWith(ctx)) {
            uri = uri.substring(ctx.length());
        }
        // 3. 页面请求（.html / 无后缀页面 / 根路径）：跳转登录页，登录成功后回跳原页面
        if (PageConstants.isPagePath(uri)) {
            String loginPath = (ctx == null || ctx.isEmpty()) ? "/home.html" : ctx + "/home.html";
            StringBuilder target = new StringBuilder(loginPath);
            // 除根路径外，均携带 redirect 参数（保留含上下文的完整原 URI，登录后回跳仍是干净 URL）
            if (!"/".equals(uri) && !uri.isEmpty()) {
                target.append("?redirect=").append(URLEncoder.encode(fullUri, "UTF-8"));
            }
            response.sendRedirect(target.toString());
            return false;
        }
        // 4. 接口请求：返回 401 + JSON，由前端提示重新登录
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"code\":\"A0001\",\"message\":\"登录已失效，请重新登录\",\"data\":null}");
        return false;
    }

    /**
     * 读取 Session 中的登录用户
     */
    private Object sessionUser(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        return session == null ? null : session.getAttribute(SESSION_USER_KEY);
    }

    /**
     * 从请求中读取记住我令牌（不存在时返回 null）
     */
    private String readRememberCookie(HttpServletRequest request) {
        if (request.getCookies() == null) {
            return null;
        }
        for (Cookie c : request.getCookies()) {
            if (REMEMBER_COOKIE_NAME.equals(c.getName())) {
                return c.getValue();
            }
        }
        return null;
    }
}
