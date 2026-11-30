package com.arch.nancheng.domain.user;

import com.arch.nancheng.common.handler.DateTypeHandler;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;

/**
 * 用户信息实体类
 * 对应数据库表 user_info
 * <p>除业务字段外，统一包含插入时间、更新时间与逻辑删除标志（删除标志位由 MyBatis-Plus 逻辑删除处理）。</p>
 */
@TableName(value = "user_info", autoResultMap = true)
@Data
public class UserInfoDO implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键
     */
    @TableId(value = "DB_ID", type = IdType.ASSIGN_UUID)
    private String dbId;

    /**
     * 用户编码
     */
    private String userCode;

    /**
     * 用户姓名
     */
    private String userName;

    /**
     * 登录密码
     */
    private String userPassword;

    /**
     * 角色标识：1=领队；2=指导老师；3=组长；4=学生
     */
    private Integer role;

    /**
     * 上级用户编码（层级管理）：学生→组长；组长→指导老师；指导老师→领队；领队为 NULL
     * <p>显式映射 {@code MANAGER_CODE} 列，避免依赖命名策略大小写差异。</p>
     */
    @TableField("MANAGER_CODE")
    private String managerCode;

    /**
     * 状态：0=正常；1=禁用
     */
    private Integer status;

    /**
     * 是否首次登录：1=是（需重置密码）；0=否（已重置）
     * <p>用户以用户名+密码首次登录后，前端据此跳转到密码重置页；重置成功后由后端置为 0。</p>
     */
    @TableField("FIRST_LOGIN")
    private Boolean firstLogin;

    /**
     * 插入时间
     */
    @TableField(typeHandler = DateTypeHandler.class, updateStrategy = FieldStrategy.NEVER)
    private Date createTime;

    /**
     * 更新时间
     */
    @TableField(typeHandler = DateTypeHandler.class)
    private Date updateTime;

    /**
     * 删除标志：0=正常，1=已删除
     */
    @TableLogic
    private Boolean deleteFlag;
}
