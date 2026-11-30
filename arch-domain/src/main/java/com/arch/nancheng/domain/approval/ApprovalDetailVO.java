package com.arch.nancheng.domain.approval;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 审批详情 VO（审批详情弹窗使用）
 * <p>聚合审批单、各审批节点与操作流水，供前端时间线展示完整审批过程。</p>
 */
@Data
public class ApprovalDetailVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 审批单
     */
    private ApprovalInstanceDO instance;

    /**
     * 审批节点列表（按轮次、节点序号排序）
     */
    private List<ApprovalTaskDO> tasks;

    /**
     * 操作流水列表（按时间倒序）
     */
    private List<ApprovalLogDO> logs;
}
