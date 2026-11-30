package com.arch.nancheng.service.impl;

import com.arch.nancheng.domain.approval.ApprovalDetailVO;
import com.arch.nancheng.domain.approval.ApprovalInstanceDO;
import com.arch.nancheng.domain.approval.ApprovalTodoVO;
import com.arch.nancheng.manager.ApprovalManager;
import com.arch.nancheng.service.ApprovalService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 审批服务实现类（委托审批引擎 Manager）
 */
@Service
public class ApprovalServiceImpl implements ApprovalService {

    @Autowired
    private ApprovalManager approvalManager;

    @Override
    public void submitInitial(String bizType, String bizId, String applicantCode) {
        approvalManager.submitInitial(bizType, bizId, applicantCode);
    }

    @Override
    public void submitFinal(String bizType, String bizId, String applicantCode) {
        approvalManager.submitFinal(bizType, bizId, applicantCode);
    }

    @Override
    public void approve(String taskId, String opinion, String operatorCode) {
        approvalManager.approve(taskId, opinion, operatorCode);
    }

    @Override
    public void reject(String taskId, String opinion, String operatorCode) {
        approvalManager.reject(taskId, opinion, operatorCode);
    }

    @Override
    public void withdraw(String bizType, String bizId, String operatorCode) {
        approvalManager.withdraw(bizType, bizId, operatorCode);
    }

    @Override
    public ApprovalDetailVO getDetail(String bizType, String bizId) {
        return approvalManager.getDetail(bizType, bizId);
    }

    @Override
    public List<ApprovalTodoVO> listTodo(String approverCode) {
        return approvalManager.listTodo(approverCode);
    }

    @Override
    public List<ApprovalInstanceDO> listDone(String applicantCode) {
        return approvalManager.listDone(applicantCode);
    }
}
