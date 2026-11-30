package com.arch.nancheng.dao.remember;

import com.arch.nancheng.domain.remember.RememberTokenDO;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 记住我令牌 Mapper 接口
 * <p>继承 MyBatis-Plus BaseMapper 获得基础增删改查，并补充按令牌查询、按令牌/用户编号逻辑删除等定制方法。</p>
 */
@Mapper
public interface RememberTokenMapper extends BaseMapper<RememberTokenDO> {

    /**
     * 按令牌查询未删除且未过期的记录
     *
     * @param token 令牌串
     * @return 命中的令牌记录，不存在/已删除/已过期则返回 null
     */
    RememberTokenDO selectByToken(@Param("token") String token);

    /**
     * 按令牌逻辑删除（吊销单个令牌）
     *
     * @param token 令牌串
     * @return 受影响行数
     */
    int deleteByToken(@Param("token") String token);

    /**
     * 按用户编号逻辑删除其全部令牌（如重新登录、修改密码时调用）
     *
     * @param userCode 用户编号
     * @return 受影响行数
     */
    int deleteByUserCode(@Param("userCode") String userCode);
}
