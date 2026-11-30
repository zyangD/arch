package com.arch.nancheng.domain.user;

import lombok.Data;

import java.io.Serializable;

/**
 * 用户对外展示对象（VO）
 * <p>字段与人员管理页面的列一一对应，供 Controller 以 JSON 返回前端。
 * 刻意不含 {@code userPassword} 字段，从对象结构上杜绝密码经接口外泄；
 * 不再需要 Controller 层逐一置空密码的兜底逻辑。</p>
 */
@Data
public class UserInfoVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键
     */
    private String dbId;

    /**
     * 用户编码（业务唯一键）
     */
    private String userCode;

    /**
     * 用户姓名
     */
    private String userName;

    /**
     * 角色标识：1=领队；2=指导老师；3=组长；4=学生
     */
    private Integer role;

    /**
     * 上级用户编码（层级管理）：学生→组长；组长→指导老师；指导老师→领队；领队为 NULL
     */
    private String managerCode;

    /**
     * 状态：0=正常；1=禁用
     */
    private Integer status;

    /**
     * 是否首次登录：1=是（需重置密码）；0=否（已重置）
     * <p>前端据此判断登录后是否跳转密码重置页。非敏感字段，可随 VO 一并返回。</p>
     */
    private Boolean firstLogin;
}
