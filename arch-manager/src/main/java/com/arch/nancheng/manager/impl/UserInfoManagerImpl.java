package com.arch.nancheng.manager.impl;

import com.arch.nancheng.common.util.Md5Util;
import com.arch.nancheng.dao.user.UserInfoMapper;
import com.arch.nancheng.domain.user.UserInfoDO;
import com.arch.nancheng.domain.user.UserInfoVO;
import com.arch.nancheng.manager.UserInfoManager;
import com.arch.nancheng.manager.assembles.UserInfoManagerAssembles;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 用户 Manager 实现类
 * <p>通过注入 dao 层的 {@link UserInfoMapper} 完成用户数据查询，为上层 service 提供能力。</p>
 */
@Component
public class UserInfoManagerImpl implements UserInfoManager {

    /**
     * 用户 Mapper，由 dao 层提供
     */
    @Autowired
    private UserInfoMapper userInfoMapper;

    /**
     * 根据用户名查询未删除的用户记录
     * <p>仅匹配 DELETE_FLAG = 0 的有效记录，用于登录前的用户名校验。</p>
     *
     * @param userName 用户姓名
     * @return 对应用户记录，不存在或已删除则返回 null
     */
    @Override
    public UserInfoDO selectByUserName(String userName) {
        QueryWrapper<UserInfoDO> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("USER_NAME", userName).eq("DELETE_FLAG", 0);
        List<UserInfoDO> list = userInfoMapper.selectList(queryWrapper);
        return list.isEmpty() ? null : list.get(0);
    }

    /**
     * 查询未删除的用户列表（按用户编号升序）
     * <p>status 非空时仅返回该状态下的用户（0=正常，1=禁用）。</p>
     *
     * @param status 用户状态（可空，非空时按状态过滤）
     * @return 用户记录列表
     */
    @Override
    public List<UserInfoDO> listUsers(Integer status) {
        QueryWrapper<UserInfoDO> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("DELETE_FLAG", 0);
        // 系统内置 admin 账号不参与人员列表/人员架构展示（也不作为上级候选、不导出）
        queryWrapper.ne("USER_CODE", "admin").ne("USER_NAME", "admin");
        if (status != null) {
            queryWrapper.eq("STATUS", status);
        }
        queryWrapper.orderByAsc("USER_CODE");
        return userInfoMapper.selectList(queryWrapper);
    }

    /**
     * 分页查询未删除的用户列表（按用户编号升序，结果已转换为 VO）
     * <p>status 非空时仅返回该状态下的用户（0=正常，1=禁用）。</p>
     *
     * @param offset 偏移量，等于 (pageNum - 1) * pageSize
     * @param size   每页数量
     * @param status 用户状态（可空，非空时按状态过滤）
     * @return 当前页用户 VO 列表
     */
    @Override
    public List<UserInfoVO> selectAllPaged(long offset, long size, Integer status) {
        return userInfoMapper.selectAllPaged(offset, size, status).stream()
                .map(UserInfoManagerAssembles::convertToUserInfoVO)
                .collect(Collectors.toList());
    }

    /**
     * 统计未删除用户总条数
     * <p>status 非空时仅统计该状态下的用户。</p>
     *
     * @param status 用户状态（可空，非空时按状态过滤）
     * @return 总记录数
     */
    @Override
    public long countAll(Integer status) {
        return userInfoMapper.countAll(status);
    }

    /**
     * 根据用户编号查询未删除的用户记录
     *
     * @param userCode 用户编号
     * @return 对应用户记录，不存在或已删除则返回 null
     */
    @Override
    public UserInfoDO selectByUserCode(String userCode) {
        QueryWrapper<UserInfoDO> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("USER_CODE", userCode).eq("DELETE_FLAG", 0);
        List<UserInfoDO> list = userInfoMapper.selectList(queryWrapper);
        return list.isEmpty() ? null : list.get(0);
    }

    /**
     * 新增或更新用户
     * <p>userCode 已存在则按主键更新（密码为空时保留原密码，其余为空字段保留原值）；否则新增（默认状态正常）。
     * 凡写入数据库的密码均经 {@link Md5Util#md5(String)} 单向散列，杜绝明文落库。</p>
     *
     * @param dto 用户数据
     */
    @Override
    public void saveUser(UserInfoDO dto) {
        if (dto == null || dto.getUserCode() == null || dto.getUserCode().trim().isEmpty()) {
            throw new IllegalArgumentException("用户编号不能为空");
        }
        String code = dto.getUserCode().trim();
        UserInfoDO existing = selectByUserCode(code);
        if (existing == null) {
            // 新增：密码必填且加密存储
            String rawPwd = dto.getUserPassword();
            if (rawPwd == null || rawPwd.trim().isEmpty()) {
                throw new IllegalArgumentException("新增用户必须设置登录密码");
            }
            // 角色层级校验：上级必须恰好高一级，不可越级/设为顶级
            String newMgrCode = dto.getManagerCode();
            validateHierarchy(dto.getRole(), newMgrCode,
                    (newMgrCode == null || newMgrCode.trim().isEmpty()) ? null : selectByUserCode(newMgrCode.trim()));
            UserInfoDO insert = new UserInfoDO();
            insert.setUserCode(code);
            insert.setUserName(dto.getUserName());
            insert.setUserPassword(Md5Util.md5(rawPwd.trim()));
            insert.setRole(dto.getRole());
            insert.setStatus(dto.getStatus() == null ? 0 : dto.getStatus());
            // 上级负责人编号：构建领队→指导老师→组长→学生的层级树
            insert.setManagerCode(dto.getManagerCode());
            // 新增用户默认处于「首次登录」状态，强制其首次登录时重置密码
            insert.setFirstLogin(true);
            insert.setDeleteFlag(false);
            userInfoMapper.insert(insert);
        } else {
            UserInfoDO upd = new UserInfoDO();
            upd.setDbId(existing.getDbId());
            // 仅当传入非空时才覆盖，避免清空已有字段
            upd.setUserName(dto.getUserName() != null ? dto.getUserName() : existing.getUserName());
            // 密码为空则保留原密码；非空则加密后覆盖
            String pwd = (dto.getUserPassword() == null || dto.getUserPassword().trim().isEmpty())
                    ? existing.getUserPassword()
                    : Md5Util.md5(dto.getUserPassword().trim());
            upd.setUserPassword(pwd);
            upd.setRole(dto.getRole() != null ? dto.getRole() : existing.getRole());
            upd.setStatus(dto.getStatus() != null ? dto.getStatus() : existing.getStatus());
            // 上级负责人编号：null 时保留原值（前端传空字符串 "" 可主动清空）
            String finalMgrCode = dto.getManagerCode() != null ? dto.getManagerCode() : existing.getManagerCode();
            Integer finalRole = dto.getRole() != null ? dto.getRole() : existing.getRole();
            // 角色层级校验：上级必须恰好高一级，不可越级/设为顶级
            validateHierarchy(finalRole, finalMgrCode,
                    (finalMgrCode == null || finalMgrCode.trim().isEmpty()) ? null : selectByUserCode(finalMgrCode.trim()));
            upd.setManagerCode(finalMgrCode);
            userInfoMapper.updateById(upd);
        }
    }

    /**
     * 更新用户上级（人员架构拖拽调整专用）
     * <p>仅更新 MANAGER_CODE 一列。校验规则：
     * ① 被调整用户必须存在且未删除；
     * ② 新上级若非空，必须也是存在的用户；
     * ③ 不能把用户挂到自己或自己的后代之下（防止成环）。</p>
     *
     * @param userCode    被调整的用户编号
     * @param managerCode 新的上级用户编号（null/空串表示设为顶级）
     */
    @Override
    public void updateManagerCode(String userCode, String managerCode) {
        if (userCode == null || userCode.trim().isEmpty()) {
            throw new IllegalArgumentException("用户编号不能为空");
        }
        String code = userCode.trim();
        UserInfoDO target = selectByUserCode(code);
        if (target == null) {
            throw new IllegalArgumentException("用户不存在：" + code);
        }
        String mgr = (managerCode == null || managerCode.trim().isEmpty()) ? null : managerCode.trim();
        UserInfoDO manager = null;
        if (mgr != null) {
            if (mgr.equals(code)) {
                throw new IllegalArgumentException("不能将用户设置为自己的上级");
            }
            manager = selectByUserCode(mgr);
            if (manager == null) {
                throw new IllegalArgumentException("上级用户不存在：" + mgr);
            }
        }
        // 角色层级校验优先：领队为顶级；指导老师→领队；组长→指导老师；学生→组长（上级角色须恰好高一级，不可越级）
        validateHierarchy(target.getRole(), mgr, manager);
        if (mgr != null) {
            // 沿着新上级的祖先链向上追溯，若遇到被调整用户本身则说明会成环
            Set<String> visited = new HashSet<>();
            String cursor = mgr;
            while (cursor != null && !cursor.trim().isEmpty()) {
                if (cursor.equals(code)) {
                    throw new IllegalArgumentException("不能将用户挂到自己的下级，否则人员架构会形成环");
                }
                if (!visited.add(cursor)) {
                    break; // 库中已有环，避免死循环
                }
                UserInfoDO ancestor = selectByUserCode(cursor);
                cursor = ancestor == null ? null : ancestor.getManagerCode();
            }
        }
        UserInfoDO upd = new UserInfoDO();
        upd.setDbId(target.getDbId());
        upd.setManagerCode(mgr);
        userInfoMapper.updateById(upd);
    }

    /**
     * 角色层级校验：领队(1) 为顶级，指导老师(2)→领队，组长(3)→指导老师，学生(4)→组长。
     * <p>规则：上级角色必须恰好比本人高一级（managerRole == role - 1），不可越级、不可平级、不可挂在低级下。</p>
     *
     * @param role    被调整用户的角色
     * @param mgrCode 新上级编号（null 表示设为顶级）
     * @param manager 新上级用户（mgrCode 非空时必须已加载）
     */
    private void validateHierarchy(Integer role, String mgrCode, UserInfoDO manager) {
        int r = (role == null) ? 0 : role;
        boolean hasMgr = (mgrCode != null && !mgrCode.trim().isEmpty());
        if (r <= 1) {
            // 领队是最高级，不应有上级
            if (hasMgr) {
                throw new IllegalArgumentException("领队为最高级，不能设置上级");
            }
            return;
        }
        // 学生/组长/指导老师都必须挂到恰好高一级的角色下，不允许越级或设为顶级
        if (!hasMgr) {
            throw new IllegalArgumentException(roleName(r) + "必须指定上一级人员作为上级，不能设为顶级");
        }
        int managerRole = (manager == null || manager.getRole() == null) ? 0 : manager.getRole();
        if (managerRole != r - 1) {
            throw new IllegalArgumentException("不可越级：" + roleName(r) + "只能挂在" + roleName(r - 1) + "下");
        }
    }

    /** 角色中文名（用于层级校验的报错提示） */
    private String roleName(int role) {
        switch (role) {
            case 1: return "领队";
            case 2: return "指导老师";
            case 3: return "组长";
            case 4: return "学生";
            default: return "未知角色";
        }
    }

    /**
     * 生成下一个用户编号：NC_ 前缀 + 3 位序号，延续数据库中已有编号的最大数值。
     * <p>解析所有未删除用户编号中的数字后缀，取最大值 +1；若无编号则自 NC_001 起。</p>
     *
     * @return 下一个用户编号，如 NC_001
     */
    @Override
    public String nextUserCode() {
        List<UserInfoDO> all = userInfoMapper.selectList(
                new QueryWrapper<UserInfoDO>().eq("DELETE_FLAG", 0));
        int max = 0;
        Pattern pattern = Pattern.compile("(\\d+)");
        for (UserInfoDO u : all) {
            String c = u.getUserCode();
            if (c == null) {
                continue;
            }
            Matcher m = pattern.matcher(c);
            String num = null;
            while (m.find()) {
                num = m.group(1);
            }
            if (num != null) {
                try {
                    max = Math.max(max, Integer.parseInt(num));
                } catch (NumberFormatException ignore) {
                    // 忽略非数字编号
                }
            }
        }
        return "NC_" + String.format("%03d", max + 1);
    }

    /**
     * 重置用户密码并清除首次登录标记
     * <p>仅更新密码（MD5 散列后）与 FIRST_LOGIN（置 0），其余字段保持不变。</p>
     *
     * @param userCode    用户编号
     * @param rawPassword 新密码明文
     */
    @Override
    public void resetPassword(String userCode, String rawPassword) {
        if (userCode == null || userCode.trim().isEmpty()) {
            throw new IllegalArgumentException("用户编号不能为空");
        }
        UserInfoDO existing = selectByUserCode(userCode.trim());
        if (existing == null) {
            throw new IllegalArgumentException("用户不存在");
        }
        UserInfoDO upd = new UserInfoDO();
        upd.setDbId(existing.getDbId());
        upd.setUserPassword(Md5Util.md5(rawPassword));
        upd.setFirstLogin(false);
        userInfoMapper.updateById(upd);
    }
}
