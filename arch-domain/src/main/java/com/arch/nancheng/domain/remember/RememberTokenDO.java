package com.arch.nancheng.domain.remember;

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
 * 记住我令牌实体类
 * 对应数据库表 remember_token
 * <p>登录时若勾选“保持登录状态”，后端生成长期有效、可吊销的令牌写入该表，并以 HttpOnly Cookie 下发给浏览器；
 * 下次访问时拦截器凭 Cookie 中的令牌自动重建会话，密码不落本地。</p>
 */
@TableName(value = "remember_token", autoResultMap = true)
@Data
public class RememberTokenDO implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键
     */
    @TableId(value = "DB_ID", type = IdType.ASSIGN_UUID)
    private String dbId;

    /**
     * 用户编号
     */
    private String userCode;

    /**
     * 令牌串（64 位十六进制）
     */
    private String token;

    /**
     * 过期时间
     */
    @TableField(typeHandler = DateTypeHandler.class)
    private Date expireTime;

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
     * 删除标志：0=正常，1=已删除（逻辑删除）
     */
    @TableLogic
    private Boolean deleteFlag;
}
