package com.arch.nancheng.service;

import com.arch.nancheng.common.enums.ApprovalStatusEnum;
import com.arch.nancheng.common.enums.RoleEnum;
import com.arch.nancheng.common.exception.ClientException;
import com.arch.nancheng.domain.user.UserInfoDO;
import com.arch.nancheng.manager.RelicInfoManager;
import com.arch.nancheng.manager.StratumInfoManager;
import com.arch.nancheng.manager.TrenchInfoManager;
import com.arch.nancheng.manager.UserInfoManager;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import javax.servlet.http.HttpSession;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;

/**
 * 轻量级数据权限框架
 * <p>依据登录用户的角色与上下级层级树（{@code user_info.MANAGER_CODE}），
 * 计算"当前用户可见的用户编码集合 = 本人 + 其全部下级"。</p>
 * <p>把原先单值过滤 {@code LEADER_CODE = 本人} / {@code USER_CODE = 本人} 统一替换为
 * {@code IN (可见集合)}，实现 4 级层级数据隔离：</p>
 * <ul>
 *     <li>学生：仅本人</li>
 *     <li>组长：本人 + 名下学生</li>
 *     <li>指导老师：本人 + 名下组长 + 组长名下学生</li>
 *     <li>领队：整棵子树（全部下属）</li>
 * </ul>
 * <p>可见集合恒含本人，绝不为空，SQL {@code IN ()} 始终安全。</p>
 * <p>注意：可见范围 != 编辑权限。编辑权限由 {@link #canEdit} 单独判定：领队全部；学生/组长仅本人；指导老师只读。</p>
 */
@Service
public class DataPermissionService {

    @Autowired
    private UserInfoManager userInfoManager;

    @Autowired
    private TrenchInfoManager trenchInfoManager;

    @Autowired
    private RelicInfoManager relicInfoManager;

    @Autowired
    private StratumInfoManager stratumInfoManager;

    /**
     * 计算可见用户编码集合（本人 + 全部下级）
     *
     * @param currentUser 当前登录用户（非空，含 userCode 与 managerCode）
     * @return 可见用户编码列表（恒含本人，至少为长度 1 的集合）
     */
    public List<String> getVisibleUserCodes(UserInfoDO currentUser) {
        if (currentUser == null || currentUser.getUserCode() == null) {
            throw new IllegalArgumentException("未登录或用户信息缺失");
        }
        // 1. 取全部未删除用户，建立"上级编码 → 直接下级编码"邻接表
        List<UserInfoDO> all = userInfoManager.listUsers(null);
        // 领队（顶层角色）可见全部用户数据：直接返回全部用户编码，避免 BFS 向下仅含本人而导致
        // "领队不在 MANAGER_CODE 树根"时过滤不到任何业务数据（探方/遗迹 LEADER_CODE 多为下级编码）。
        if (currentUser.getRole() != null
                && RoleEnum.TEAM_LEADER.getCode() == currentUser.getRole().intValue()) {
            List<String> allCodes = new ArrayList<>();
            for (UserInfoDO u : all) {
                if (u.getUserCode() != null && !u.getUserCode().trim().isEmpty()) {
                    allCodes.add(u.getUserCode().trim());
                }
            }
            return allCodes;
        }
        Map<String, List<String>> childrenMap = new HashMap<>();
        for (UserInfoDO u : all) {
            String mgr = u.getManagerCode();
            if (mgr != null && !mgr.trim().isEmpty() && u.getUserCode() != null) {
                childrenMap.computeIfAbsent(mgr.trim(), k -> new ArrayList<>()).add(u.getUserCode());
            }
        }
        // 2. 从当前用户出发 BFS 收集本人 + 全部后代
        List<String> result = new ArrayList<>();
        Set<String> visited = new HashSet<>();
        Queue<String> queue = new LinkedList<>();
        String start = currentUser.getUserCode();
        queue.add(start);
        visited.add(start);
        while (!queue.isEmpty()) {
            String cur = queue.poll();
            result.add(cur);
            List<String> kids = childrenMap.get(cur);
            if (kids != null) {
                for (String kid : kids) {
                    if (visited.add(kid)) {
                        queue.add(kid);
                    }
                }
            }
        }
        return result;
    }

    /**
     * 从会话取当前登录用户后计算可见用户编码集合
     *
     * @param session HTTP 会话（含 "user" 属性）
     * @return 可见用户编码列表
     */
    public List<String> getVisibleUserCodes(HttpSession session) {
        if (session == null) {
            throw new IllegalArgumentException("未登录或会话已失效");
        }
        UserInfoDO user = (UserInfoDO) session.getAttribute("user");
        return getVisibleUserCodes(user);
    }

    // ==================== 数据编辑权限 ====================

    /**
     * 判断指定用户是否可编辑"归属人为 ownerUserCode"的探方/遗迹数据。
     * <ul>
     *     <li>领队(1)：可编辑全部探方/遗迹数据；</li>
     *     <li>学生(4)/组长(3)：仅可编辑归属人为本人的数据（1/3/4 状态另由状态锁拦截）；</li>
     *     <li>指导老师(2)：只读，任何情况下均不可编辑。</li>
     * </ul>
     *
     * @param user          当前登录用户（非空）
     * @param ownerUserCode 数据归属人用户编码（探方 LEADER_CODE / 遗迹所属探方 LEADER_CODE）
     * @return 是否允许编辑
     */
    public boolean canEdit(UserInfoDO user, String ownerUserCode) {
        if (user == null || user.getRole() == null || ownerUserCode == null) {
            return false;
        }
        int role = user.getRole().intValue();
        if (RoleEnum.TEAM_LEADER.getCode() == role) {
            return true;
        }
        // 学生(4)/组长(3)：仅可编辑归属人为本人的数据；1/3/4 状态另由 assertXxxEditableByStatus 拦截
        if (RoleEnum.STUDENT.getCode() == role || RoleEnum.GROUP_LEADER.getCode() == role) {
            return user.getUserCode() != null && user.getUserCode().trim().equals(ownerUserCode.trim());
        }
        // 指导老师(2) 仅可查看，不可编辑
        return false;
    }

    private UserInfoDO currentUser(HttpSession session) {
        if (session == null) {
            return null;
        }
        return (UserInfoDO) session.getAttribute("user");
    }

    /**
     * 校验当前用户是否可编辑指定探方（按探方编号解析归属人）。
     * <p>探方处于 审批中(1)/终审中(3)/已通过(4) 三种状态时，仅领队(role=1)可修改；
     * 其余角色（含学生/组长/指导老师）均无修改权限。其余状态按角色常规权限处理。</p>
     *
     * @param session    会话（含当前登录用户）
     * @param trenchCode 探方编号
     */
    public void assertCanEditTrench(HttpSession session, String trenchCode) {
        UserInfoDO user = currentUser(session);
        if (user == null) {
            throw new ClientException("未登录或会话已失效");
        }
        // 审批中/终审中/已通过：仅领队可修改（角色感知，与前端 square-edit.html 一致）
        assertTrenchEditableByStatus(user, trenchInfoManager.getStatusByTrenchCode(trenchCode), "探方");
        checkEditable(user, trenchInfoManager.getLeaderCodeByTrenchCode(trenchCode), "探方");
    }

    /**
     * 校验当前用户是否可编辑指定探方子表记录（按子表主键反查所属探方）。
     *
     * @param session 会话（含当前登录用户）
     * @param dbId    探方子表（附件/登记项）主键
     */
    public void assertCanEditTrenchByChildDbId(HttpSession session, String dbId) {
        UserInfoDO user = currentUser(session);
        if (user == null) {
            throw new ClientException("未登录或会话已失效");
        }
        String trenchCode = trenchInfoManager.getTrenchCodeByChildDbId(dbId);
        // 审批中/终审中/已通过：仅领队可修改（角色感知）
        assertTrenchEditableByStatus(user, trenchInfoManager.getStatusByTrenchCode(trenchCode), "探方");
        checkEditable(user, trenchInfoManager.getLeaderCodeByTrenchCode(trenchCode), "探方");
    }

    /**
     * 校验当前用户是否可编辑指定地层记录（按地层主键反查所属探方）。
     *
     * @param session 会话（含当前登录用户）
     * @param dbId    地层主键
     */
    public void assertCanEditStratumByDbId(HttpSession session, String dbId) {
        UserInfoDO user = currentUser(session);
        if (user == null) {
            throw new ClientException("未登录或会话已失效");
        }
        String trenchCode = stratumInfoManager.selectTrenchCodeByDbId(dbId);
        if (trenchCode == null || trenchCode.trim().isEmpty()) {
            throw new ClientException("地层记录不存在");
        }
        // 审批中/终审中/已通过：仅领队可修改（角色感知）
        assertTrenchEditableByStatus(user, trenchInfoManager.getStatusByTrenchCode(trenchCode), "地层");
        checkEditable(user, trenchInfoManager.getLeaderCodeByTrenchCode(trenchCode), "地层");
    }

    /** 校验当前用户是否可查看指定地层的数据（只做可见性判定，不做状态锁） */
    public void assertCanViewStratumByDbId(HttpSession session, String dbId) {
        String trenchCode = stratumInfoManager.selectTrenchCodeByDbId(dbId);
        if (trenchCode == null || trenchCode.trim().isEmpty()) {
            throw new ClientException("地层记录不存在");
        }
        assertCanViewTrench(session, trenchCode);
    }

    /**
     * 校验当前用户是否可查看指定探方的数据（统计表下载等只读操作）。
     * <p>只做可见性判定，不做编辑权限与审批状态锁判定，因此只读角色也能导出其可见范围内的数据。</p>
     *
     * @param session    会话（含当前登录用户）
     * @param trenchCode 探方编号
     */
    public void assertCanViewTrench(HttpSession session, String trenchCode) {
        UserInfoDO user = currentUser(session);
        if (user == null) {
            throw new ClientException("未登录或会话已失效");
        }
        String leaderCode = trenchInfoManager.getLeaderCodeByTrenchCode(trenchCode);
        if (leaderCode == null || leaderCode.trim().isEmpty()) {
            // 无归属信息（历史数据）：不做限制，交由业务层处理
            return;
        }
        List<String> visibleCodes = getVisibleUserCodes(session);
        if (!visibleCodes.contains(leaderCode.trim())) {
            throw new ClientException("无权查看该探方的数据");
        }
    }

    /**
     * 校验当前用户是否可编辑指定遗迹（按所属探方编号解析归属人）。
     *
     * @param session    会话（含当前登录用户）
     * @param trenchCode 遗迹所属探方编号
     */
    public void assertCanEditRelicByTrenchCode(HttpSession session, String trenchCode) {
        UserInfoDO user = currentUser(session);
        if (user == null) {
            throw new ClientException("未登录或会话已失效");
        }
        checkEditable(user, trenchInfoManager.getLeaderCodeByTrenchCode(trenchCode), "遗迹");
    }

    /**
     * 校验当前用户是否可查看指定遗迹的数据（只读操作，如导出下载）。
     * <p>口径与遗迹列表查询一致：遗迹的归属人（所属探方负责人）须落在当前用户的可见范围内
     * （本人 + 全部下级；领队可见全部）。<b>只做可见性判定，不做编辑权限与审批状态锁判定</b>，
     * 因此指导老师（只读角色）也能正常导出其可见范围内的数据。</p>
     *
     * @param session   会话（含当前登录用户）
     * @param relicCode 遗迹编号
     */
    public void assertCanViewRelic(HttpSession session, String relicCode) {
        UserInfoDO user = currentUser(session);
        if (user == null) {
            throw new ClientException("未登录或会话已失效");
        }
        String trenchCode = relicInfoManager.getTrenchCodeByRelicCode(relicCode);
        if (trenchCode == null) {
            throw new ClientException("遗迹不存在：" + relicCode);
        }
        String leaderCode = trenchInfoManager.getLeaderCodeByTrenchCode(trenchCode);
        if (leaderCode == null || leaderCode.trim().isEmpty()) {
            // 无归属信息（历史数据）：不做限制，交由业务层处理
            return;
        }
        List<String> visibleCodes = getVisibleUserCodes(session);
        if (!visibleCodes.contains(leaderCode.trim())) {
            throw new ClientException("无权查看该遗迹的数据");
        }
    }

    /**
     * 校验当前用户是否可编辑指定遗迹（按遗迹编号解析所属探方）。
     *
     * @param session   会话（含当前登录用户）
     * @param relicCode 遗迹编号
     */
    public void assertCanEditRelicByRelicCode(HttpSession session, String relicCode) {
        UserInfoDO user = currentUser(session);
        if (user == null) {
            throw new ClientException("未登录或会话已失效");
        }
        // 状态锁（角色感知）：初审中(1)/终审中(3)/已通过(4) 仅领队可改；已撤销(8) 等其余状态按角色常规权限处理。
        // 与探方 assertTrenchEditableByStatus 取齐，保证「领队在遗迹所有状态都可编辑」；学生/组长撤销后可在 8 态继续编辑。
        Integer relicStatus = relicInfoManager.getStatusByRelicCode(relicCode);
        assertRelicEditableByStatus(user, relicStatus, "遗迹");
        String trenchCode = relicInfoManager.getTrenchCodeByRelicCode(relicCode);
        checkEditable(user, trenchInfoManager.getLeaderCodeByTrenchCode(trenchCode), "遗迹");
    }

    /**
     * 校验当前用户是否可编辑指定遗迹（按遗迹主键解析所属探方）。
     *
     * @param session 会话（含当前登录用户）
     * @param dbId    遗迹主键
     */
    public void assertCanEditRelicByDbId(HttpSession session, String dbId) {
        UserInfoDO user = currentUser(session);
        if (user == null) {
            throw new ClientException("未登录或会话已失效");
        }
        // 状态锁（角色感知）：初审中(1)/终审中(3)/已通过(4) 仅领队可改；已撤销(8) 等其余状态按角色常规权限处理。
        Integer relicStatus = relicInfoManager.getStatusByDbId(dbId);
        assertRelicEditableByStatus(user, relicStatus, "遗迹");
        String trenchCode = relicInfoManager.getTrenchCodeByRelicDbId(dbId);
        checkEditable(user, trenchInfoManager.getLeaderCodeByTrenchCode(trenchCode), "遗迹");
    }

    private void checkEditable(UserInfoDO user, String ownerUserCode, String dataType) {
        if (!canEdit(user, ownerUserCode)) {
            throw new ClientException("当前角色无权编辑该" + dataType + "数据（仅领队可编辑全部；学生/组长仅可编辑本人数据）");
        }
    }

    /**
     * 校验当前用户是否可编辑指定遗迹的「陶片重量统计表」子表数据（按遗迹主键解析所属探方）。
     * <p>语义与 {@link #assertCanEditRelicByDbId} 完全一致：继承遗迹主表的审批状态锁
     * （初审中/终审中/已通过仅领队可改）与归属判定（学生/组长仅可编辑本人数据，指导老师只读）。</p>
     *
     * @param session 会话（含当前登录用户）
     * @param dbId    遗迹主键
     */
    public void assertCanEditRelicPotteryWeightByDbId(HttpSession session, String dbId) {
        UserInfoDO user = currentUser(session);
        if (user == null) {
            throw new ClientException("未登录或会话已失效");
        }
        // 状态锁（角色感知）：初审中(1)/终审中(3)/已通过(4) 仅领队可改
        Integer relicStatus = relicInfoManager.getStatusByDbId(dbId);
        assertRelicEditableByStatus(user, relicStatus, "遗迹");
        String trenchCode = relicInfoManager.getTrenchCodeByRelicDbId(dbId);
        checkEditable(user, trenchInfoManager.getLeaderCodeByTrenchCode(trenchCode), "遗迹");
    }

    /**
     * 探方状态锁（角色感知）：初审中(1)/终审中(3)/已通过(4) 三种状态下，仅领队(role=1)可修改，
     * 其余角色（含学生/组长/指导老师）均无修改权限；其余状态（保存/初审通过待终审/驳回态/已撤销）按角色常规权限处理。
     * <p>遗迹已统一改用 {@link #assertRelicEditableByStatus} 同构实现，两处锁定集合保持一致。</p>
     *
     * @param user     当前登录用户（含角色编码）
     * @param status   探方当前审批状态（trench_info.STATUS）
     * @param dataType 数据类型文案（探方），用于异常提示
     */
    private void assertTrenchEditableByStatus(UserInfoDO user, Integer status, String dataType) {
        if (status == null) {
            return;
        }
        boolean locked = ApprovalStatusEnum.INITIAL_REVIEW.getCode().equals(status)
                || ApprovalStatusEnum.FINAL_REVIEW.getCode().equals(status)
                || ApprovalStatusEnum.APPROVED.getCode().equals(status);
        if (locked && (user.getRole() == null
                || RoleEnum.TEAM_LEADER.getCode() != user.getRole().intValue())) {
            throw new ClientException("该" + dataType + "处于初审中/终审中/已通过状态，仅领队可修改");
        }
    }

    /**
     * 遗迹状态锁（角色感知）：初审中(1)/终审中(3)/已通过(4) 三种状态下，仅领队(role=1)可修改，
     * 其余角色（含学生/组长/指导老师）均无修改权限；其余状态按角色常规权限处理。
     * <p>与探方 {@link #assertTrenchEditableByStatus} 取齐，满足：
     * 领队在遗迹所有状态（含 1/3/4/8）均可编辑；学生/组长仅在 1/3/4 三态只读；
     * 撤销后状态为「已撤销」(8) 不在锁定集合，学生/组长按归属人校验通过即可继续编辑并重新发起初审。</p>
     *
     * @param user     当前登录用户（含角色编码）
     * @param status   遗迹当前审批状态（relic_info.STATUS）
     * @param dataType 数据类型文案（遗迹），用于异常提示
     */
    private void assertRelicEditableByStatus(UserInfoDO user, Integer status, String dataType) {
        if (status == null) {
            return;
        }
        boolean locked = ApprovalStatusEnum.INITIAL_REVIEW.getCode().equals(status)
                || ApprovalStatusEnum.FINAL_REVIEW.getCode().equals(status)
                || ApprovalStatusEnum.APPROVED.getCode().equals(status);
        if (locked && (user.getRole() == null
                || RoleEnum.TEAM_LEADER.getCode() != user.getRole().intValue())) {
            throw new ClientException("该" + dataType + "处于初审中/终审中/已通过状态，仅领队可修改");
        }
    }
}
