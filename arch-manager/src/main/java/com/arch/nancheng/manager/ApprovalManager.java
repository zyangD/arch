package com.arch.nancheng.manager;

import com.arch.nancheng.domain.approval.ApprovalDetailVO;
import com.arch.nancheng.domain.approval.ApprovalInstanceDO;
import com.arch.nancheng.domain.approval.ApprovalTodoVO;

import java.util.List;

/**
 * 审批引擎 Manager 接口
 * <p>封装审批单的创建、轮次流转、节点审批/驳回，以及审批事件触发的消息生成与业务状态同步。</p>
 */
public interface ApprovalManager {

    /**
     * 发起初审（学生/组长对探方/遗迹；学生仅对日记）
     *
     * @param bizType       业务类型（trench/relic/diary）
     * @param bizId         业务对象主键
     * @param applicantCode 申请人编码（当前登录用户）
     */
    void submitInitial(String bizType, String bizId, String applicantCode);

    /**
     * 发起终审（仅初审通过、待发起终审时可用；申请人须为原发起人）
     *
     * @param bizType       业务类型
     * @param bizId         业务对象主键
     * @param applicantCode 申请人编码
     */
    void submitFinal(String bizType, String bizId, String applicantCode);

    /**
     * 审批通过当前节点
     *
     * @param taskId        审批节点主键
     * @param opinion       审批意见
     * @param operatorCode  操作人编码（须为该节点审批人）
     */
    void approve(String taskId, String opinion, String operatorCode);

    /**
     * 驳回当前节点
     *
     * @param taskId        审批节点主键
     * @param opinion       驳回意见
     * @param operatorCode  操作人编码（须为该节点审批人）
     */
    void reject(String taskId, String opinion, String operatorCode);

    /**
     * 撤销审批流（探方/遗迹：组长或学生作为申请人在初审中/终审中主动撤销）
     * <p>作废全部待审批节点、清除该业务的待办未读消息，业务对象与审批单同步置为「已撤销」(8)，
     * 之后申请人可继续编辑并重新发起初审。</p>
     *
     * @param bizType       业务类型（仅 trench / relic）
     * @param bizId         业务对象主键
     * @param operatorCode  操作人编码（须为组长或学生且为该审批单原申请人）
     */
    void withdraw(String bizType, String bizId, String operatorCode);

    /**
     * 查询某业务对象的审批详情（审批单 + 节点 + 流水）
     *
     * @param bizType 业务类型
     * @param bizId   业务对象主键
     * @return 审批详情；无审批单返回 null
     */
    ApprovalDetailVO getDetail(String bizType, String bizId);

    /**
     * 查询待我审批的节点列表（消息中心“待办”）
     *
     * @param approverCode 审批人编码
     * @return 待办 VO 列表
     */
    List<ApprovalTodoVO> listTodo(String approverCode);

    /**
     * 查询我发起的审批列表
     *
     * @param applicantCode 申请人编码
     * @return 审批单列表（按创建时间倒序）
     */
    List<ApprovalInstanceDO> listDone(String applicantCode);
}
