package com.arch.nancheng.web;

import com.arch.nancheng.common.response.PageResult;
import com.arch.nancheng.common.response.Result;
import com.arch.nancheng.domain.approval.ApprovalDetailVO;
import com.arch.nancheng.domain.approval.ApprovalInstanceDO;
import com.arch.nancheng.domain.approval.ApprovalTodoVO;
import com.arch.nancheng.domain.user.UserInfoDO;
import com.arch.nancheng.service.ApprovalService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpSession;
import java.util.List;

/**
 * 审批流控制器
 * <p>提供发起初审/终审、审批通过/驳回、待办列表、我发起的列表与审批详情接口。
 * 当前登录用户取自会话（{@code session} 的 "user" 属性），作为申请人与审批人身份。</p>
 */
@RestController
@RequestMapping("/approval")
public class ApprovalController {

    @Autowired
    private ApprovalService approvalService;

    private UserInfoDO currentUser(HttpSession session) {
        return (UserInfoDO) session.getAttribute("user");
    }

    @PostMapping("/submitInitial")
    public Result<Void> submitInitial(@RequestParam("bizType") String bizType, @RequestParam("bizId") String bizId, HttpSession session) {
        UserInfoDO user = currentUser(session);
        if (user == null) {
            return Result.failed("请先登录后再提交审批");
        }
        approvalService.submitInitial(bizType, bizId, user.getUserCode());
        return Result.success(null);
    }

    @PostMapping("/submitFinal")
    public Result<Void> submitFinal(@RequestParam("bizType") String bizType, @RequestParam("bizId") String bizId, HttpSession session) {
        UserInfoDO user = currentUser(session);
        if (user == null) {
            return Result.failed("请先登录后再提交审批");
        }
        approvalService.submitFinal(bizType, bizId, user.getUserCode());
        return Result.success(null);
    }

    @PostMapping("/approve")
    public Result<Void> approve(@RequestParam("taskId") String taskId, @RequestParam(value = "opinion", required = false) String opinion, HttpSession session) {
        UserInfoDO user = currentUser(session);
        if (user == null) {
            return Result.failed("请先登录后再审批");
        }
        approvalService.approve(taskId, opinion, user.getUserCode());
        return Result.success(null);
    }

    @PostMapping("/reject")
    public Result<Void> reject(@RequestParam("taskId") String taskId, @RequestParam(value = "opinion", required = false) String opinion, HttpSession session) {
        UserInfoDO user = currentUser(session);
        if (user == null) {
            return Result.failed("请先登录后再审批");
        }
        approvalService.reject(taskId, opinion, user.getUserCode());
        return Result.success(null);
    }

    /**
     * 撤销审批流（探方/遗迹，组长或学生作为申请人在初审中/终审中可撤销；撤销后状态置「已撤销」(8)，可编辑并重新发起初审）
     */
    @PostMapping("/withdraw")
    public Result<Void> withdraw(@RequestParam("bizType") String bizType, @RequestParam("bizId") String bizId, HttpSession session) {
        UserInfoDO user = currentUser(session);
        if (user == null) {
            return Result.failed("请先登录后再撤销审批");
        }
        approvalService.withdraw(bizType, bizId, user.getUserCode());
        return Result.success(null);
    }

    @GetMapping("/todoList")
    public PageResult<ApprovalTodoVO> todoList(@RequestParam(value = "pageNum", defaultValue = "1") long pageNum,
                                              @RequestParam(value = "pageSize", defaultValue = "10") long pageSize,
                                              HttpSession session) {
        UserInfoDO user = currentUser(session);
        if (user == null) {
            return PageResult.build(pageNum, pageSize, 0, java.util.Collections.emptyList());
        }
        List<ApprovalTodoVO> list = approvalService.listTodo(user.getUserCode());
        // 简单分页：后端已按时间倒序返回全部，这里在内存分页（待办量通常较小）
        long total = list.size();
        long from = Math.max(0, (pageNum - 1) * pageSize);
        long to = Math.min(list.size(), from + pageSize);
        List<ApprovalTodoVO> page = from >= list.size() ? java.util.Collections.emptyList() : list.subList((int) from, (int) to);
        return PageResult.build(pageNum, pageSize, total, page);
    }

    @GetMapping("/doneList")
    public PageResult<ApprovalInstanceDO> doneList(@RequestParam(value = "pageNum", defaultValue = "1") long pageNum,
                                                  @RequestParam(value = "pageSize", defaultValue = "10") long pageSize,
                                                  HttpSession session) {
        UserInfoDO user = currentUser(session);
        if (user == null) {
            return PageResult.build(pageNum, pageSize, 0, java.util.Collections.emptyList());
        }
        List<ApprovalInstanceDO> list = approvalService.listDone(user.getUserCode());
        long total = list.size();
        long from = Math.max(0, (pageNum - 1) * pageSize);
        long to = Math.min(list.size(), from + pageSize);
        List<ApprovalInstanceDO> page = from >= list.size() ? java.util.Collections.emptyList() : list.subList((int) from, (int) to);
        return PageResult.build(pageNum, pageSize, total, page);
    }

    @GetMapping("/detail")
    public Result<ApprovalDetailVO> detail(@RequestParam("bizType") String bizType, @RequestParam("bizId") String bizId) {
        return Result.success(approvalService.getDetail(bizType, bizId));
    }
}
