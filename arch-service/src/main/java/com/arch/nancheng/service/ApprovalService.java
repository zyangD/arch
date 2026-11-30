package com.arch.nancheng.service;

import com.arch.nancheng.domain.approval.ApprovalDetailVO;
import com.arch.nancheng.domain.approval.ApprovalInstanceDO;
import com.arch.nancheng.domain.approval.ApprovalTodoVO;

import java.util.List;

/**
 * 审批服务接口
 */
public interface ApprovalService {

    void submitInitial(String bizType, String bizId, String applicantCode);

    void submitFinal(String bizType, String bizId, String applicantCode);

    void approve(String taskId, String opinion, String operatorCode);

    void reject(String taskId, String opinion, String operatorCode);

    void withdraw(String bizType, String bizId, String operatorCode);

    ApprovalDetailVO getDetail(String bizType, String bizId);

    List<ApprovalTodoVO> listTodo(String approverCode);

    List<ApprovalInstanceDO> listDone(String applicantCode);
}
