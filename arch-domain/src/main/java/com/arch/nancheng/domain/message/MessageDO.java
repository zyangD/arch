package com.arch.nancheng.domain.message;

import com.arch.nancheng.common.handler.DateTypeHandler;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;

/**
 * 消息实体类（消息中心）
 * <p>由审批事件驱动生成：待办（待我审批）、审批通过/驳回结果通知（发给申请人）等。</p>
 */
@TableName(value = "message", autoResultMap = true)
@Data
public class MessageDO implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键
     */
    @TableId(value = "DB_ID", type = IdType.ASSIGN_UUID)
    private String dbId;

    /**
     * 接收人编码
     */
    @TableField("RECEIVER_CODE")
    private String receiverCode;

    /**
     * 接收人姓名
     */
    @TableField("RECEIVER_NAME")
    private String receiverName;

    /**
     * 发送人编码（系统消息可为空）
     */
    @TableField("SENDER_CODE")
    private String senderCode;

    /**
     * 发送人姓名
     */
    @TableField("SENDER_NAME")
    private String senderName;

    /**
     * 消息类型（TODO/APPROVE/REJECT/SYSTEM），见 MessageTypeEnum
     */
    @TableField("TYPE")
    private String type;

    /**
     * 关联业务类型（trench/relic/diary）
     */
    @TableField("BIZ_TYPE")
    private String bizType;

    /**
     * 关联业务对象主键
     */
    @TableField("BIZ_ID")
    private String bizId;

    /**
     * 消息标题
     */
    @TableField("TITLE")
    private String title;

    /**
     * 消息内容
     */
    @TableField("CONTENT")
    private String content;

    /**
     * 已读状态（0未读/1已读），见 MessageReadEnum
     */
    @TableField("READ_FLAG")
    private Integer readFlag;

    /**
     * 插入时间
     */
    @TableField(typeHandler = DateTypeHandler.class)
    private Date createTime;

    /**
     * 删除标志：0=正常，1=已删除
     */
    @TableLogic
    private Boolean deleteFlag;
}
