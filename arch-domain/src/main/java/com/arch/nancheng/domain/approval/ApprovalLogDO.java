package com.arch.nancheng.domain.approval;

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
 * 审批流水实体类（操作审计）
 * <p>记录审批单的每一次动作（发起初审/发起终审/通过/驳回）及意见，供详情页时间线展示。</p>
 */
@TableName(value = "approval_log", autoResultMap = true)
@Data
public class ApprovalLogDO implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键
     */
    @TableId(value = "DB_ID", type = IdType.ASSIGN_UUID)
    private String dbId;

    /**
     * 所属审批单主键
     */
    @TableField("INSTANCE_ID")
    private String instanceId;

    /**
     * 操作人编码
     */
    @TableField("OPERATOR_CODE")
    private String operatorCode;

    /**
     * 操作人姓名
     */
    @TableField("OPERATOR_NAME")
    private String operatorName;

    /**
     * 动作（SUBMIT_INITIAL/SUBMIT_FINAL/APPROVE/REJECT），见 ApprovalActionEnum
     */
    @TableField("ACTION")
    private String action;

    /**
     * 审批意见
     */
    @TableField("OPINION")
    private String opinion;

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
