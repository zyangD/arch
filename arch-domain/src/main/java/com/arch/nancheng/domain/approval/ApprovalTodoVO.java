package com.arch.nancheng.domain.approval;

import com.arch.nancheng.common.handler.DateTypeHandler;
import com.baomidou.mybatisplus.annotation.TableField;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;

/**
 * 待我审批事项 VO（消息中心“待办”Tab 使用）
 * <p>由 {@code approval_task} 与所属 {@code approval_instance} 组装而成，便于前端直接展示。</p>
 */
@Data
public class ApprovalTodoVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 审批节点主键
     */
    private String taskId;

    /**
     * 所属审批单主键
     */
    private String instanceId;

    /**
     * 业务类型编码（trench/relic/diary）
     */
    private String bizType;

    /**
     * 业务类型中文名（探方/遗迹/日记）
     */
    private String bizTypeName;

    /**
     * 业务对象主键
     */
    private String bizId;

    /**
     * 申请人姓名
     */
    private String applicantName;

    /**
     * 遗迹编号（仅 bizType=relic 时填充，用于消息中心标题展示“探方号+遗迹号+初审/终审”）
     */
    private String relicCode;

    /**
     * 探方编号（仅 bizType=relic 时填充，关联 relic_info.TRENCH_CODE）
     */
    private String trenchCode;

    /**
     * 日记日期（仅 bizType=diary 时填充，关联 diary_info.DIARY_DATE，形如 2026-09-03）
     */
    private String diaryDate;

    /**
     * 阶段标签（如“初审-指导老师”）
     */
    private String stageLabel;

    /**
     * 节点状态编码（0待审批/1已通过/2已驳回）
     */
    private Integer status;

    /**
     * 节点状态中文名
     */
    private String statusName;

    /**
     * 任务创建时间
     */
    @TableField(typeHandler = DateTypeHandler.class)
    private Date createTime;
}
