package com.arch.nancheng.manager.impl;

import com.arch.nancheng.dao.remember.RememberTokenMapper;
import com.arch.nancheng.domain.remember.RememberTokenDO;
import com.arch.nancheng.manager.RememberTokenManager;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.util.Calendar;
import java.util.Date;

/**
 * 记住我令牌 Manager 实现类
 * <p>通过注入 dao 层的 {@link RememberTokenMapper} 完成令牌的持久化与校验。</p>
 */
@Component
public class RememberTokenManagerImpl implements RememberTokenManager {

    /**
     * 令牌 Mapper，由 dao 层提供
     */
    @Autowired
    private RememberTokenMapper rememberTokenMapper;

    /**
     * 令牌有效期（天），可通过配置 nanchen.remember.token-valid-days 覆盖，默认 30 天
     */
    @Value("${nanchen.remember.token-valid-days:30}")
    private int tokenValidDays;

    private static final SecureRandom RANDOM = new SecureRandom();

    @Override
    public String createToken(String userCode) {
        String token = generateToken();
        Date now = new Date();
        RememberTokenDO entity = new RememberTokenDO();
        entity.setUserCode(userCode);
        entity.setToken(token);
        entity.setCreateTime(now);
        entity.setUpdateTime(now);
        // 过期时间 = 当前时间 + tokenValidDays 天
        Calendar calendar = Calendar.getInstance();
        calendar.setTime(now);
        calendar.add(Calendar.DAY_OF_MONTH, tokenValidDays);
        entity.setExpireTime(calendar.getTime());
        entity.setDeleteFlag(false);
        rememberTokenMapper.insert(entity);
        return token;
    }

    @Override
    public String validateToken(String token) {
        if (token == null || token.isEmpty()) {
            return null;
        }
        RememberTokenDO entity = rememberTokenMapper.selectByToken(token);
        return entity == null ? null : entity.getUserCode();
    }

    @Override
    public void revokeToken(String token) {
        if (token == null || token.isEmpty()) {
            return;
        }
        rememberTokenMapper.deleteByToken(token);
    }

    @Override
    public void revokeAllForUser(String userCode) {
        if (userCode == null || userCode.isEmpty()) {
            return;
        }
        rememberTokenMapper.deleteByUserCode(userCode);
    }

    /**
     * 生成 64 位十六进制随机令牌串（32 字节 SecureRandom）
     *
     * @return 令牌串
     */
    private String generateToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        StringBuilder sb = new StringBuilder(64);
        for (byte b : bytes) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }
}
