package com.arch.nancheng.manager;

import com.arch.nancheng.domain.user.UserInfoDO;
import com.arch.nancheng.domain.user.UserInfoVO;

import java.util.List;

/**
 * 用户 Manager 接口
 * <p>为上层 service 提供用户数据的查询与维护能力（登录校验、人员管理等使用）。</p>
 */
public interface UserInfoManager {

    /**
     * 根据用户名查询未删除的用户记录
     *
     * @param userName 用户姓名
     * @return 对应用户记录，不存在或已删除则返回 null
     */
    UserInfoDO selectByUserName(String userName);

    /**
     * 查询未删除的用户列表（按用户编号升序）
     * <p>人员管理模块使用；status 非空时仅返回该状态下的用户（0=正常，1=禁用）。</p>
     *
     * @param status 用户状态（可空，非空时按状态过滤）
     * @return 用户记录列表
     */
    List<UserInfoDO> listUsers(Integer status);

    /**
     * 分页查询未删除的用户列表（按用户编号升序，结果已转换为 VO）
     * <p>人员管理模块分页展示使用；status 非空时仅返回该状态下的用户（0=正常，1=禁用）。</p>
     *
     * @param offset 偏移量，等于 (pageNum - 1) * pageSize
     * @param size   每页数量
     * @param status 用户状态（可空，非空时按状态过滤）
     * @return 当前页用户 VO 列表
     */
    List<UserInfoVO> selectAllPaged(long offset, long size, Integer status);

    /**
     * 统计未删除用户总条数
     * <p>status 非空时仅统计该状态下的用户。</p>
     *
     * @param status 用户状态（可空，非空时按状态过滤）
     * @return 总记录数
     */
    long countAll(Integer status);

    /**
     * 根据用户编号查询未删除的用户记录
     *
     * @param userCode 用户编号
     * @return 对应用户记录，不存在或已删除则返回 null
     */
    UserInfoDO selectByUserCode(String userCode);

    /**
     * 新增或更新用户
     * <p>若 userCode 已存在则按主键更新其余字段（密码为空时保留原密码）；否则新增（默认首次登录，需重置密码）。</p>
     *
     * @param dto 用户数据（含 userCode、userName、userPassword、role、status）
     */
    void saveUser(UserInfoDO dto);

    /**
     * 更新用户上级（人员架构拖拽调整专用）
     * <p>仅更新 MANAGER_CODE 一列；会校验 userCode 存在，并防止把某个用户挂到其自身后代之下形成环。
     * managerCode 传 null 或空串表示设为顶级（无上级）。</p>
     *
     * @param userCode   被调整的用户编号
     * @param managerCode 新的上级用户编号（null/空串表示顶级）
     * @throws IllegalArgumentException 用户不存在，或新上级是其自身/后代（成环）
     */
    void updateManagerCode(String userCode, String managerCode);

    /**
     * 重置用户密码并清除首次登录标记
     * <p>将明文新密码经 MD5 单向散列后覆盖存储，并将 FIRST_LOGIN 置为 0（已重置）。
     * 仅更新密码与首登标记两列，其余字段保持不变。</p>
     *
     * @param userCode    用户编号
     * @param rawPassword 新密码明文（调用方需先行校验长度等规则）
     */
    void resetPassword(String userCode, String rawPassword);

    /**
     * 生成下一个用户编号（规则：NC_ 前缀 + 3 位序号，延续数据库中已有编号的最大值）
     * <p>例如当前最大编号为 NC_003，则返回 NC_004；若库中无编号则返回 NC_001。</p>
     *
     * @return 下一个用户编号，如 NC_001
     */
    String nextUserCode();
}
