package com.arch.nancheng.common.enums;

/**
 * 用户角色枚举（4 级层级权限）
 * <p>层级关系：1=领队（顶层）→ 2=指导老师 → 3=组长 → 4=学生。</p>
 * <p>上级通过 {@code user_info.MANAGER_CODE} 指向直接上级的用户编码；领队为根（MANAGER_CODE 为 NULL）。</p>
 */
public enum RoleEnum {

    TEAM_LEADER(1, "领队"),
    INSTRUCTOR(2, "指导老师"),
    GROUP_LEADER(3, "组长"),
    STUDENT(4, "学生");

    private final int code;
    private final String roleName;

    RoleEnum(int code, String roleName) {
        this.code = code;
        this.roleName = roleName;
    }

    public int getCode() {
        return code;
    }

    public String getRoleName() {
        return roleName;
    }

    /**
     * 是否为顶层角色（领队）
     */
    public boolean isTopLevel() {
        return this == TEAM_LEADER;
    }

    /**
     * 按编码解析角色枚举；编码非法时返回 null
     */
    public static RoleEnum fromCode(Integer code) {
        if (code == null) {
            return null;
        }
        for (RoleEnum role : values()) {
            if (role.code == code) {
                return role;
            }
        }
        return null;
    }

    /**
     * 取角色中文名；编码非法时返回 null
     */
    public static String roleNameOf(Integer code) {
        RoleEnum role = fromCode(code);
        return role != null ? role.roleName : null;
    }
}
