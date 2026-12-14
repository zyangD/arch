package com.arch.nancheng.web;

import com.arch.nancheng.common.response.PageResult;
import com.arch.nancheng.common.response.Result;
import com.arch.nancheng.domain.user.UserInfoDO;
import com.arch.nancheng.domain.user.UserInfoVO;
import com.arch.nancheng.manager.RememberTokenManager;
import com.arch.nancheng.manager.assembles.UserInfoManagerAssembles;
import com.arch.nancheng.service.UserInfoService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;
import java.util.List;

/**
 * 用户控制器
 * <p>对外提供用户登录接口；登录成功后用户信息（剔除密码）存入 HTTP Session。
 * 勾选“保持登录状态”时，后端签发可吊销的 HttpOnly 令牌（remember_token 表），密码不落本地。</p>
 */
@RestController
@RequestMapping("/user")
public class UserController {

    /**
     * 记住我令牌在浏览器 Cookie 中的名称（HttpOnly）
     */
    public static final String REMEMBER_COOKIE_NAME = "nanchenRemember";

    /**
     * 用户服务，负责登录校验等业务处理
     */
    @Autowired
    private UserInfoService userInfoService;

    /**
     * 记住我令牌 Manager，负责令牌的签发、校验与吊销
     */
    @Autowired
    private RememberTokenManager rememberTokenManager;

    /**
     * 令牌有效期（天），与 remember_token 表 EXPIRE_TIME 及 Cookie 寿命保持一致
     */
    @Value("${nanchen.remember.token-valid-days:30}")
    private int tokenValidDays;

    /**
     * 用户登录
     * <p>根据用户姓名与密码完成校验，登录成功后将用户信息（已剔除密码）保存在 Session（key="user"）。
     * 若勾选“保持登录状态”，则先吊销该用户全部旧令牌，再签发新令牌并写入 HttpOnly Cookie，实现跨会话自动登录。</p>
     *
     * @param userName   用户姓名
     * @param password   登录密码
     * @param rememberMe 是否保持登录状态
     * @param request    HTTP 请求，用于获取 Session
     * @param response   HTTP 响应，用于写入/清除记住我 Cookie
     * @return 登录成功的用户信息（已剔除密码）
     */
    @PostMapping("/login")
    public Result<UserInfoVO> login(@RequestParam("userName") String userName,
                                    @RequestParam("password") String password,
                                    @RequestParam(value = "rememberMe", required = false, defaultValue = "false") boolean rememberMe,
                                    HttpServletRequest request, HttpServletResponse response) {
        // 内部校验得到 DO（已剔除密码字段），Session 仍存 DO 供权限判断复用；
        // 对外响应统一以 UserInfoVO 返回，从对象结构杜绝密码外泄。
        UserInfoDO user = userInfoService.login(userName, password);
        if (user == null) {
            return Result.failed("用户名或密码错误");
        }
        // 登录成功，将用户信息（已剔除密码）保存在 Session 中
        request.getSession().setAttribute("user", user);

        // 记住我：先吊销该用户全部旧令牌，再按需签发新令牌，避免多设备/重复登录产生冗余令牌
        rememberTokenManager.revokeAllForUser(user.getUserCode());
        if (rememberMe) {
            String token = rememberTokenManager.createToken(user.getUserCode());
            addRememberCookie(response, token);
        } else {
            clearRememberCookie(response);
        }

        return Result.success(UserInfoManagerAssembles.convertToUserInfoVO(user));
    }

    /**
     * 用户登出
     * <p>吊销记住我令牌、清除对应 Cookie，并销毁当前 Session，跳转回登录页 /home.html，
     * 供各页面“退出”链接调用。</p>
     *
     * @param request  HTTP 请求，用于读取令牌 Cookie 与获取 Session
     * @param response HTTP 响应，用于清除 Cookie 与重定向回登录页
     * @throws IOException 重定向失败时抛出
     */
    @GetMapping("/logout")
    public void logout(HttpServletRequest request, HttpServletResponse response) throws IOException {
        // 吊销记住我令牌并清除 Cookie
        String token = readRememberCookie(request);
        if (token != null) {
            rememberTokenManager.revokeToken(token);
        }
        clearRememberCookie(response);
        // 销毁当前 Session
        if (request.getSession(false) != null) {
            request.getSession(false).invalidate();
        }
        response.sendRedirect(request.getContextPath() + "/home.html");
    }

    /**
     * 获取当前登录用户
     * <p>供前端探测“记住我”自动登录状态：已登录（含凭令牌自动重建会话）时返回用户信息，否则返回失败。
     * 该接口受登录拦截器保护，拦截器会在 Session 缺失且存在有效令牌时先自动重建会话。</p>
     *
     * @param session HTTP 会话
     * @return 当前登录用户信息（已剔除密码）
     */
    @GetMapping("/me")
    public Result<UserInfoVO> me(HttpSession session) {
        UserInfoDO user = (UserInfoDO) session.getAttribute("user");
        if (user == null) {
            return Result.failed("未登录");
        }
        return Result.success(UserInfoManagerAssembles.convertToUserInfoVO(user));
    }

    /**
     * 首次登录后重置密码
     * <p>仅允许已登录用户（首次登录流程中，登录接口已建立会话）重置本人的密码：
     * 校验新密码非空且长度不小于 6 位，经 MD5 散列后覆盖存储，并将 FIRST_LOGIN 置为 0。
     * 重置成功后由前端跳转回登录页，并主动登出当前会话，强制以新密码重新登录。</p>
     *
     * @param newPassword 新密码明文
     * @param session     HTTP 会话，用于取当前登录用户
     * @return 操作结果
     */
    @PostMapping("/resetPassword")
    public Result<String> resetPassword(@RequestParam("newPassword") String newPassword,
                                        HttpSession session) {
        UserInfoDO user = (UserInfoDO) session.getAttribute("user");
        if (user == null) {
            return Result.failed("未登录或会话已失效");
        }
        if (newPassword == null || newPassword.trim().isEmpty()) {
            return Result.failed("新密码不能为空");
        }
        if (newPassword.trim().length() < 6) {
            return Result.failed("密码长度至少 6 位");
        }
        userInfoService.resetPassword(user.getUserCode(), newPassword.trim());
        // 刷新会话中的用户对象：本次重置已将 FIRST_LOGIN 置 0，立即同步到 Session，
        // 避免 /user/me 在登出前仍返回陈旧的 firstLogin=true，保证状态一致
        UserInfoDO fresh = userInfoService.selectByUserCode(user.getUserCode());
        if (fresh != null) {
            fresh.setUserPassword(null);
            session.setAttribute("user", fresh);
        }
        return Result.success("密码重置成功");
    }

    /**
     * 校验当前登录用户是否为领队（role=1）
     * <p>人员管理为领队专有模块，非领队（含未登录、学生）一律拒绝，避免用户密码等敏感数据泄露。</p>
     *
     * @param session HTTP 会话
     * @return 非领队时返回错误结果；领队时返回 null
     */
    private Result<?> assertLeader(HttpSession session) {
        UserInfoDO user = (UserInfoDO) session.getAttribute("user");
        if (user == null || user.getRole() == null || user.getRole() != 1) {
            return Result.failed("无权限，仅领队可访问人员管理");
        }
        return null;
    }

    /**
     * 查询用户列表（人员管理模块，仅领队）
     * <p>返回全部未删除用户（密码字段一律剔除，前端仅用于展示与编辑回填，绝不下发明文/密文）。
     * status 非空时按状态过滤（0=正常，1=禁用）。</p>
     *
     * @param status 用户状态（可空）
     * @return 用户记录列表
     */
    @GetMapping("/list")
    public Result<List<UserInfoVO>> list(@RequestParam(value = "status", required = false) Integer status,
                                        HttpSession session) {
        Result<?> guard = assertLeader(session);
        if (guard != null) {
            return (Result<List<UserInfoVO>>) guard;
        }
        // 经 assembler 转换为 VO（不含密码字段），前端仅用于展示与编辑回填
        List<UserInfoVO> users = UserInfoManagerAssembles.convertToUserInfoVOList(userInfoService.listUsers(status));
        return Result.success(users);
    }

    /**
     * 分页查询用户列表（人员管理模块，仅领队）
     * <p>通过页码与每页数量进行分页查询，返回分页结果（含当前页数据与总记录数）。
     * status 非空时按状态过滤（0=正常，1=禁用）。响应结构与探方/遗迹列表的 listPage 保持一致，
     * 便于前端复用同一套 laypage 分页交互。</p>
     *
     * @param pageNum  页码，默认 1
     * @param pageSize 每页数量，默认 10
     * @param status   用户状态（可空，非空时按状态过滤）
     * @param session  HTTP 会话（用于领队权限校验）
     * @return 用户信息分页结果（元素为不含密码的 VO）
     */
    @GetMapping("/listPage")
    public PageResult<UserInfoVO> listPage(@RequestParam(value = "pageNum", defaultValue = "1") long pageNum,
                                           @RequestParam(value = "pageSize", defaultValue = "10") long pageSize,
                                           @RequestParam(value = "status", required = false) Integer status,
                                           HttpSession session) {
        Result<?> guard = assertLeader(session);
        if (guard != null) {
            // 分页端点返回裸 PageResult（与探方/遗迹一致），无权限时抛异常，
            // 由 GlobalExceptionHandler 统一转为 JSON 错误响应
            throw new IllegalArgumentException(guard.getMessage());
        }
        return userInfoService.selectAllPaged(pageNum, pageSize, status);
    }

    /**
     * 生成下一个用户编号（NC_xxx 规则，延续库内最大编号，仅领队）
     * <p>新增人员弹窗打开时调用，用于预填只读的用户编号字段。</p>
     *
     * @return 下一个用户编号，如 NC_001
     */
    @GetMapping("/nextCode")
    public Result<String> nextCode(HttpSession session) {
        Result<?> guard = assertLeader(session);
        if (guard != null) {
            return (Result<String>) guard;
        }
        return Result.success(userInfoService.nextUserCode());
    }

    /**
     * 新增或更新用户（仅领队）
     * <p>根据 userCode 是否存在自动判定新增或更新（密码为空时保留原密码）。</p>
     *
     * @param dto 用户数据（userCode、userName、userPassword、role、status）
     * @return 操作结果
     */
    @PostMapping("/save")
    public Result<String> save(@RequestBody UserInfoDO dto, HttpSession session) {
        Result<?> guard = assertLeader(session);
        if (guard != null) {
            return (Result<String>) guard;
        }
        userInfoService.saveUser(dto);
        return Result.success("保存成功");
    }

    /**
     * 导出用户数据（人员管理模块，仅领队）
     * <p>返回当前筛选条件下的全部用户（密码字段已剔除），由前端生成名为「人员信息表」的 Excel 文件，
     * 导出列中不包含密码。</p>
     *
     * @param status 用户状态（可空）
     * @return 用户记录列表
     */
    @GetMapping("/exportData")
    public Result<List<UserInfoVO>> exportData(@RequestParam(value = "status", required = false) Integer status,
                                               HttpSession session) {
        Result<?> guard = assertLeader(session);
        if (guard != null) {
            return (Result<List<UserInfoVO>>) guard;
        }
        // 经 assembler 转换为 VO（不含密码字段），导出列中不包含密码
        List<UserInfoVO> users = UserInfoManagerAssembles.convertToUserInfoVOList(userInfoService.listUsers(status));
        return Result.success(users);
    }

    /**
     * 更新人员上级（人员架构拖拽调整，仅领队）
     * <p>供「人员架构」页面拖拽节点后调用；后端会校验用户存在性并防止形成环。</p>
     *
     * @param userCode    被调整的用户编号
     * @param managerCode 新的上级用户编号（可空，空表示设为顶级）
     * @param session     HTTP 会话
     * @return 操作结果
     */
    @PostMapping("/updateManager")
    public Result<String> updateManager(@RequestParam("userCode") String userCode,
                                        @RequestParam(value = "managerCode", required = false) String managerCode,
                                        HttpSession session) {
        Result<?> guard = assertLeader(session);
        if (guard != null) {
            return (Result<String>) guard;
        }
        try {
            userInfoService.updateManagerCode(userCode, managerCode);
            return Result.success("人员架构已更新");
        } catch (IllegalArgumentException e) {
            return Result.failed(e.getMessage());
        }
    }

    /**
     * 写入记住我 Cookie（HttpOnly，路径为根，生命周期与令牌有效期一致）
     *
     * @param response HTTP 响应
     * @param token    令牌串
     */
    private void addRememberCookie(HttpServletResponse response, String token) {
        Cookie cookie = new Cookie(REMEMBER_COOKIE_NAME, token);
        cookie.setHttpOnly(true);
        cookie.setPath("/");
        cookie.setMaxAge(tokenValidDays * 24 * 60 * 60);
        response.addCookie(cookie);
    }

    /**
     * 清除记住我 Cookie（将 Max-Age 置 0，浏览器收到后立即失效）
     *
     * @param response HTTP 响应
     */
    private void clearRememberCookie(HttpServletResponse response) {
        Cookie cookie = new Cookie(REMEMBER_COOKIE_NAME, "");
        cookie.setHttpOnly(true);
        cookie.setPath("/");
        cookie.setMaxAge(0);
        response.addCookie(cookie);
    }

    /**
     * 从请求中读取记住我令牌（不存在时返回 null）
     *
     * @param request HTTP 请求
     * @return 令牌串或 null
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
