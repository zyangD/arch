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

import java.util.List;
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
            upd.setManagerCode(dto.getManagerCode() != null ? dto.getManagerCode() : existing.getManagerCode());
            userInfoMapper.updateById(upd);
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
