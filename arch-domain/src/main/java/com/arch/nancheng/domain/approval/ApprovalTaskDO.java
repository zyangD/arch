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
 * 审批节点（任务）实体类
 * <p>每个审批节点对应审批链中的一级审批人；探方/遗迹每轮 2 个节点（指导老师、领队），日记 1 个节点（组长）。</p>
 */
@TableName(value = "approval_task", autoResultMap = true)
@Data
public class ApprovalTaskDO implements Serializable {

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
     * 轮次：1=初审轮，2=终审轮
     */
    @TableField("ROUND")
    private Integer round;

    /**
     * 同轮内节点序号（从 1 递增，按顺序流转）
     */
    @TableField("NODE_NO")
    private Integer nodeNo;

    /**
     * 审批人角色（1领队/2指导老师/3组长/4学生），见 RoleEnum
     */
    @TableField("APPROVER_ROLE")
    private Integer approverRole;

    /**
     * 审批人编码
     */
    @TableField("APPROVER_CODE")
    private String approverCode;

    /**
     * 审批人姓名
     */
    @TableField("APPROVER_NAME")
    private String approverName;

    /**
     * 阶段标签（如“初审-指导老师”“终审-领队”“组长审批”），用于详情展示
     */
    @TableField("STAGE_LABEL")
    private String stageLabel;

    /**
     * 节点状态（0待审批/1已通过/2已驳回），见 ApprovalTaskStatusEnum
     */
    @TableField("STATUS")
    private Integer status;

    /**
     * 审批意见
     */
    @TableField("OPINION")
    private String opinion;

    /**
     * 审批时间
     */
    @TableField(typeHandler = DateTypeHandler.class)
    private Date approveTime;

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
