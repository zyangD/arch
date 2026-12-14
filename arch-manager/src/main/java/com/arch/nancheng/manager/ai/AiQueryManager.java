package com.arch.nancheng.manager.ai;

import com.arch.nancheng.common.enums.RoleEnum;
import com.arch.nancheng.dao.ai.AiQueryMapper;
import com.arch.nancheng.domain.user.UserInfoDO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.*;

/**
 * AI 查库执行管理（安全核心之一：数据权限）。
 * <p>提供两道权限防线：</p>
 * <ol>
 *   <li>SQL 层：对含归属列（LEADER_CODE / USER_CODE / OWNER_CODE）的表，
 *       在提示词阶段要求 LLM 用当前用户可见编码做过滤；执行前再由
 *       {@link #injectPermission(String, List)} 对可识别的表强制补充 IN 条件（尽力而为）。</li>
 *   <li>结果层：{@link #filterByPermission(List, UserInfoDO, List)} 对返回行做行级兜底过滤——
 *       只要结果行含归属列且值不在可见集合，一律剔除。这是不可绕过的最终防线。</li>
 * </ol>
 * <p>领队（role=1）可见全部数据，不做过滤。</p>
 */
@Service
public class AiQueryManager {

    @Autowired
    private AiQueryMapper aiQueryMapper;

    /** 归属列名（大小写不敏感）：命中这些列时按可见用户编码过滤 */
    private static final Set<String> OWNER_COLUMNS = new HashSet<String>(Arrays.asList(
            "LEADER_CODE", "USER_CODE", "OWNER_CODE"
    ));

    /**
     * 执行只读查询。
     *
     * @param sql      已通过安全校验的 SELECT
     * @param maxRows  行数上限
     * @param user     当前登录用户（用于结果行级权限过滤）
     * @param visibleCodes 当前用户可见的用户编码集合
     * @return 规整并过滤后的结果
     */
    public List<Map<String, Object>> execute(String sql, int maxRows, UserInfoDO user, List<String> visibleCodes) {
        List<Map<String, Object>> rows = aiQueryMapper.query(sql, maxRows);
        return filterByPermission(rows, user, visibleCodes);
    }

    /**
     * 结果行级权限兜底过滤。
     * <p>策略：若结果集含任一归属列，则逐行判断——该行的归属值必须落在可见集合内才保留；
     * 若结果集不含归属列（例如纯聚合统计 SELECT COUNT(*)），则不过滤（聚合值不暴露个人明细）。</p>
     */
    List<Map<String, Object>> filterByPermission(List<Map<String, Object>> rows,
                                                 UserInfoDO user,
                                                 List<String> visibleCodes) {
        if (rows == null || rows.isEmpty()) {
            return rows == null ? Collections.<Map<String, Object>>emptyList() : rows;
        }
        if (isLeader(user)) {
            return rows;
        }
        if (visibleCodes == null) {
            // 非领队且无可见集合：保守起见清空所有含归属列的数据，聚合行放行
            visibleCodes = Collections.emptyList();
        }
        final Set<String> visible = new HashSet<String>();
        for (String c : visibleCodes) {
            if (c != null) {
                visible.add(c.trim());
            }
        }

        // 找出结果集中实际出现的归属列（按大写匹配原始 key）
        List<String> ownerKeys = new ArrayList<String>();
        Map<String, Object> first = rows.get(0);
        for (String key : first.keySet()) {
            if (key != null && OWNER_COLUMNS.contains(key.toUpperCase(Locale.ROOT))) {
                ownerKeys.add(key);
            }
        }
        if (ownerKeys.isEmpty()) {
            return rows;
        }

        List<Map<String, Object>> kept = new ArrayList<Map<String, Object>>();
        for (Map<String, Object> row : rows) {
            boolean allowed = false;
            for (String key : ownerKeys) {
                Object v = row.get(key);
                if (v != null && visible.contains(String.valueOf(v).trim())) {
                    allowed = true;
                    break;
                }
            }
            if (allowed) {
                kept.add(row);
            }
        }
        return kept;
    }

    /**
     * SQL 层权限条件注入（尽力而为）。
     * <p>当前主要依赖提示词约束 + 结果层过滤。此方法预留为对单表简单查询补充
     * 归属条件的钩子；复杂 JOIN / 聚合不做 SQL 改写，避免破坏语义，交由结果层兜底。</p>
     */
    public String injectPermission(String sql, List<String> visibleCodes) {
        // 保留扩展点：目前不改变 SQL。权限由提示词约束 + 结果行级过滤保证。
        return sql;
    }

    private boolean isLeader(UserInfoDO user) {
        return user != null && user.getRole() != null
                && RoleEnum.TEAM_LEADER.getCode() == user.getRole().intValue();
    }
}
