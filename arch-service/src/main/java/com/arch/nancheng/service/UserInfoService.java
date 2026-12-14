package com.arch.nancheng.service;

import com.arch.nancheng.common.response.PageResult;
import com.arch.nancheng.domain.user.UserInfoDO;
import com.arch.nancheng.domain.user.UserInfoVO;

import javax.servlet.http.HttpSession;
import java.util.List;

/**
 * 用户 Service 接口
 */
public interface UserInfoService {

    /**
     * 根据用户姓名与密码登录
     *
     * @param userName 用户姓名
     * @param password 登录密码
     * @return 登录成功的用户信息（已剔除密码字段）；校验失败（用户不存在、密码错误或账号被禁用）时返回 null
     */
    UserInfoDO login(String userName, String password);

    /**
     * 计算当前登录用户可见的用户编码集合（本人 + 全部下级）
     * <p>依据层级树（{@code user_info.MANAGER_CODE}）做 BFS：领队返回整棵子树，
     * 指导老师返回本人+组长+学生，组长返回本人+学生，学生仅本人。集合恒含本人，绝不为空。</p>
     *
     * @param session HTTP 会话（含 "user" 属性）
     * @return 可见用户编码列表
     */
    List<String> getVisibleUserCodes(HttpSession session);

    /**
     * 计算指定用户可见的用户编码集合（本人 + 全部下级）
     *
     * @param currentUser 当前用户（含 userCode 与 managerCode）
     * @return 可见用户编码列表
     */
    List<String> getVisibleUserCodes(UserInfoDO currentUser);

    /**
     * 查询用户列表（人员管理模块）
     *
     * @param status 用户状态（可空，非空时按状态过滤：0=正常，1=禁用）
     * @return 用户记录列表
     */
    List<UserInfoDO> listUsers(Integer status);

    /**
     * 分页查询用户列表（人员管理模块）
     * <p>在 service 层完成分页逻辑：校验并修正分页参数、计算偏移量，
     * 分别获取当前页数据与总记录数，组装为 {@link PageResult}（元素为不含密码的 VO）。</p>
     *
     * @param pageNum  页码（从 1 开始）
     * @param pageSize 每页数量
     * @param status   用户状态（可空，非空时按状态过滤：0=正常，1=禁用）
     * @return 用户分页结果，包含当前页数据与总记录数
     */
    PageResult<UserInfoVO> selectAllPaged(long pageNum, long pageSize, Integer status);

    /**
     * 根据用户编号查询用户
     *
     * @param userCode 用户编号
     * @return 用户记录，不存在则返回 null
     */
    UserInfoDO selectByUserCode(String userCode);

    /**
     * 新增或更新用户
     *
     * @param dto 用户数据
     */
    void saveUser(UserInfoDO dto);

    /**
     * 更新用户上级（人员架构拖拽调整），含防环校验
     *
     * @param userCode    被调整的用户编号
     * @param managerCode 新的上级用户编号（null/空串表示设为顶级）
     */
    void updateManagerCode(String userCode, String managerCode);

    /**
     * 重置用户密码并清除首次登录标记
     *
     * @param userCode    用户编号
     * @param rawPassword 新密码明文
     */
    void resetPassword(String userCode, String rawPassword);

    /**
     * 生成下一个用户编号（NC_xxx 规则）
     *
     * @return 下一个用户编号
     */
    String nextUserCode();
}
