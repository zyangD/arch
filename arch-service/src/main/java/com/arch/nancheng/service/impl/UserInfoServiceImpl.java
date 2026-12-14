package com.arch.nancheng.service.impl;

import com.arch.nancheng.common.response.PageResult;
import com.arch.nancheng.common.util.Md5Util;
import com.arch.nancheng.domain.user.UserInfoDO;
import com.arch.nancheng.domain.user.UserInfoVO;
import com.arch.nancheng.manager.UserInfoManager;
import com.arch.nancheng.service.DataPermissionService;
import com.arch.nancheng.service.UserInfoService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import javax.servlet.http.HttpSession;
import java.util.List;

/**
 * 用户 Service 实现类
 * <p>通过注入 manager 层的 {@link UserInfoManager} 完成用户查询与登录校验。</p>
 */
@Service
public class UserInfoServiceImpl implements UserInfoService {

    /**
     * 用户 Manager，由 manager 层提供
     */
    @Autowired
    private UserInfoManager userInfoManager;

    /**
     * 轻量级数据权限框架，负责计算可见用户编码集合
     */
    @Autowired
    private DataPermissionService dataPermissionService;

    /**
     * 根据用户姓名与密码登录
     * <p>查询未删除的用户记录，依次校验账号状态与密码，校验通过后返回（剔除密码字段）。
     * 密码比对采用 MD5 单向散列：将输入密码散列后与库内密文比对；为兼容历史明文账号，
     * 在密文比对失败且输入与库内明文一致时也视为通过（建议尽快通过编辑重置为密文）。</p>
     *
     * @param userName 用户姓名
     * @param password 登录密码（明文）
     * @return 登录成功的用户信息（已剔除密码字段）
     * @throws IllegalArgumentException 当用户不存在、密码错误或账号被禁用时抛出
     */
    @Override
    public UserInfoDO login(String userName, String password) {
        if (userName == null || userName.trim().isEmpty() || password == null || password.trim().isEmpty()) {
            return null;
        }
        // 1. 按用户名查询有效用户
        UserInfoDO user = userInfoManager.selectByUserName(userName.trim());
        if (user == null) {
            return null;
        }
        // 2. 账号禁用校验
        if (user.getStatus() != null && user.getStatus() == 1) {
            return null;
        }
        // 3. 密码校验：优先密文比对，兼容历史明文
        String stored = user.getUserPassword();
        String inputMd5 = Md5Util.md5(password);
        boolean matched = inputMd5 != null && inputMd5.equals(stored)
                || (password.equals(stored)); // 明文兼容：库内仍为明文的历史账号
        if (!matched) {
            return null;
        }
        // 4. 剔除密码字段，避免回传敏感信息
        user.setUserPassword(null);
        return user;
    }

    /**
     * 计算当前登录用户可见的用户编码集合（本人 + 全部下级）
     * <p>依据层级树（{@code user_info.MANAGER_CODE}）做 BFS：领队返回整棵子树，
     * 指导老师返回本人+组长+学生，组长返回本人+学生，学生仅本人。集合恒含本人，绝不为空。</p>
     *
     * @param session HTTP 会话（含 "user" 属性）
     * @return 可见用户编码列表
     */
    @Override
    public List<String> getVisibleUserCodes(HttpSession session) {
        return dataPermissionService.getVisibleUserCodes(session);
    }

    /**
     * 计算指定用户可见的用户编码集合（本人 + 全部下级）
     *
     * @param currentUser 当前用户（含 userCode 与 managerCode）
     * @return 可见用户编码列表
     */
    @Override
    public List<String> getVisibleUserCodes(UserInfoDO currentUser) {
        return dataPermissionService.getVisibleUserCodes(currentUser);
    }

    /**
     * 查询用户列表（人员管理模块），直接透传 manager 能力。
     *
     * @param status 用户状态（可空）
     * @return 用户记录列表
     */
    @Override
    public List<UserInfoDO> listUsers(Integer status) {
        return userInfoManager.listUsers(status);
    }

    /**
     * 分页查询用户列表（人员管理模块），直接透传 manager 能力并在本层组装分页结果。
     * <p>分页逻辑与探方/遗迹列表保持一致：页码最小为 1，每页数量最小为 10，
     * 偏移量按 (pageNum - 1) * pageSize 计算，最终由 {@link PageResult#build} 组装。</p>
     *
     * @param pageNum  页码（从 1 开始）
     * @param pageSize 每页数量
     * @param status   用户状态（可空，非空时按状态过滤：0=正常，1=禁用）
     * @return 用户分页结果（元素为不含密码的 VO）
     */
    @Override
    public PageResult<UserInfoVO> selectAllPaged(long pageNum, long pageSize, Integer status) {
        // 1. 分页参数校验与修正：页码最小为 1，每页数量最小为 10
        if (pageNum < 1) {
            pageNum = 1;
        }
        if (pageSize < 1) {
            pageSize = 10;
        }
        // 2. 计算偏移量（(pageNum - 1) * pageSize）
        long offset = (pageNum - 1) * pageSize;
        // 3. 查询当前页数据与总记录数
        List<UserInfoVO> list = userInfoManager.selectAllPaged(offset, pageSize, status);
        long total = userInfoManager.countAll(status);
        // 4. 组装分页结果
        return PageResult.build(pageNum, pageSize, total, list);
    }

    /**
     * 根据用户编号查询用户，直接透传 manager 能力。
     *
     * @param userCode 用户编号
     * @return 用户记录，不存在则返回 null
     */
    @Override
    public UserInfoDO selectByUserCode(String userCode) {
        return userInfoManager.selectByUserCode(userCode);
    }

    /**
     * 新增或更新用户，直接透传 manager 能力。
     *
     * @param dto 用户数据
     */
    @Override
    public void saveUser(UserInfoDO dto) {
        userInfoManager.saveUser(dto);
    }

    /**
     * 更新用户上级（人员架构拖拽调整），直接透传 manager 能力。
     *
     * @param userCode    被调整的用户编号
     * @param managerCode 新的上级用户编号（null/空串表示设为顶级）
     */
    @Override
    public void updateManagerCode(String userCode, String managerCode) {
        userInfoManager.updateManagerCode(userCode, managerCode);
    }

    /**
     * 生成下一个用户编号，直接透传 manager 能力。
     *
     * @return 下一个用户编号
     */
    @Override
    public String nextUserCode() {
        return userInfoManager.nextUserCode();
    }

    /**
     * 重置用户密码并清除首次登录标记，直接透传 manager 能力。
     *
     * @param userCode    用户编号
     * @param rawPassword 新密码明文
     */
    @Override
    public void resetPassword(String userCode, String rawPassword) {
        userInfoManager.resetPassword(userCode, rawPassword);
    }
}
