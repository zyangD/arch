package com.arch.nancheng.manager;

/**
 * 记住我令牌 Manager 接口
 * <p>为上层（登录控制器、登录拦截器）提供令牌的签发、校验与吊销能力，实现“保持登录状态”而密码不落本地。</p>
 */
public interface RememberTokenManager {

    /**
     * 为指定用户生成并持久化一个记住我令牌
     *
     * @param userCode 用户编号
     * @return 生成的令牌串
     */
    String createToken(String userCode);

    /**
     * 校验令牌有效性
     *
     * @param token 令牌串
     * @return 令牌有效（存在、未删除、未过期）时返回对应用户编号，否则返回 null
     */
    String validateToken(String token);

    /**
     * 吊销指定令牌（登出或令牌轮换时调用）
     *
     * @param token 令牌串
     */
    void revokeToken(String token);

    /**
     * 吊销某用户的全部令牌（重新登录、修改密码等场景，避免旧令牌继续可用）
     *
     * @param userCode 用户编号
     */
    void revokeAllForUser(String userCode);
}
