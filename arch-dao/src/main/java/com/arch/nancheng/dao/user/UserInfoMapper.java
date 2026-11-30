package com.arch.nancheng.dao.user;

import com.arch.nancheng.domain.user.UserInfoDO;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 用户信息 Mapper 接口
 * 继承 MyBatis-Plus BaseMapper，基础增删改查由其提供。
 */
public interface UserInfoMapper extends BaseMapper<UserInfoDO> {

    /**
     * 分页查询未删除的用户列表（按用户编号升序）
     *
     * @param offset 偏移量，等于 (pageNum - 1) * pageSize
     * @param size   每页数量
     * @param status 用户状态（可空，非空时按状态过滤：0=正常，1=禁用）
     * @return 当前页用户记录列表
     */
    List<UserInfoDO> selectAllPaged(@Param("offset") long offset, @Param("size") long size, @Param("status") Integer status);

    /**
     * 统计未删除用户总条数
     *
     * @param status 用户状态（可空，非空时仅统计该状态下的用户）
     * @return 总记录数
     */
    long countAll(@Param("status") Integer status);
}
