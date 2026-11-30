package com.arch.nancheng.manager.impl;

import com.arch.nancheng.common.enums.ApprovalActionEnum;
import com.arch.nancheng.common.enums.ApprovalBizTypeEnum;
import com.arch.nancheng.common.enums.ApprovalStatusEnum;
import com.arch.nancheng.common.enums.ApprovalTaskStatusEnum;
import com.arch.nancheng.common.enums.MessageReadEnum;
import com.arch.nancheng.common.enums.MessageTypeEnum;
import com.arch.nancheng.common.enums.RoleEnum;
import com.arch.nancheng.dao.approval.ApprovalInstanceMapper;
import com.arch.nancheng.dao.approval.ApprovalLogMapper;
import com.arch.nancheng.dao.approval.ApprovalTaskMapper;
import com.arch.nancheng.dao.diary.DiaryInfoMapper;
import com.arch.nancheng.dao.message.MessageMapper;
import com.arch.nancheng.dao.relic.RelicInfoMapper;
import com.arch.nancheng.dao.trench.TrenchInfoMapper;
import com.arch.nancheng.domain.approval.ApprovalDetailVO;
import com.arch.nancheng.domain.approval.ApprovalInstanceDO;
import com.arch.nancheng.domain.approval.ApprovalLogDO;
import com.arch.nancheng.domain.approval.ApprovalTaskDO;
import com.arch.nancheng.domain.approval.ApprovalTodoVO;
import com.arch.nancheng.domain.diary.DiaryInfoDO;
import com.arch.nancheng.domain.message.MessageDO;
import com.arch.nancheng.domain.relic.RelicInfoDO;
import com.arch.nancheng.domain.user.UserInfoDO;
import com.arch.nancheng.manager.ApprovalManager;
import com.arch.nancheng.manager.MessageManager;
import com.arch.nancheng.manager.UserInfoManager;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 审批引擎实现类
 * <p>按业务类型与角色定位审批人（探方/遗迹两轮制：组长 + 指导老师 + 领队；日记单级：组长），
 * 在提交、通过、驳回时同步业务对象 status、生成审批节点与流水，并由消息服务推送消息。</p>
 */
@Component
public class ApprovalManagerImpl implements ApprovalManager {

    @Autowired
    private ApprovalInstanceMapper approvalInstanceMapper;
    @Autowired
    private ApprovalTaskMapper approvalTaskMapper;
    @Autowired
    private ApprovalLogMapper approvalLogMapper;
    @Autowired
    private MessageMapper messageMapper;
    @Autowired
    private UserInfoManager userInfoManager;
    @Autowired
    private TrenchInfoMapper trenchInfoMapper;
    @Autowired
    private RelicInfoMapper relicInfoMapper;
    @Autowired
    private DiaryInfoMapper diaryInfoMapper;

    /** 系统发送人（用于结果通知的发送方占位） */
    private static final String SYSTEM_CODE = "SYSTEM";
    private static final String SYSTEM_NAME = "系统";

    @Override
    public void submitInitial(String bizType, String bizId, String applicantCode) {
        ApprovalBizTypeEnum biz = ApprovalBizTypeEnum.getByCode(bizType);
        if (biz == null) {
            throw new IllegalArgumentException("未知业务类型");
        }
        UserInfoDO applicant = requireUser(applicantCode);
        Integer role = applicant.getRole();
        if (biz == ApprovalBizTypeEnum.DIARY) {
            // 日记审批对申请人角色放开：学生 / 组长 / 指导老师 / 领队 均可提交；审批链按申请人角色动态推导
            if (role == null || (role != RoleEnum.STUDENT.getCode()
                    && role != RoleEnum.GROUP_LEADER.getCode()
                    && role != RoleEnum.INSTRUCTOR.getCode()
                    && role != RoleEnum.TEAM_LEADER.getCode())) {
                throw new IllegalArgumentException("当前角色不可提交日记审批");
            }
        } else {
            if (role == null || (role != RoleEnum.GROUP_LEADER.getCode() && role != RoleEnum.STUDENT.getCode())) {
                throw new IllegalArgumentException("仅组长或学生可发起探方/遗迹审批");
            }
        }
        // 探方/遗迹：仅「探方负责人 = 本人」可发起审批，组长不得对组员数据操作（2026-11-14 用户再次明确）
        assertBizOwner(bizType, bizId, applicant);

        ApprovalInstanceDO inst = findInstance(bizType, bizId);
        // 允许重新发起初审的状态：保存(0) / 已驳回(5,日记) / 初审驳回(6) / 已撤销(8,撤销初审后重提)。
        // 初审通过待终审(2) 与终审驳回(7) 只能发起终审，初审结果保留，不允许回到初审。
        if (inst != null && inst.getStatus() != null
                && inst.getStatus() != ApprovalStatusEnum.DRAFT.getCode()
                && inst.getStatus() != ApprovalStatusEnum.REJECTED.getCode()
                && inst.getStatus() != ApprovalStatusEnum.INITIAL_REJECTED.getCode()
                && inst.getStatus() != ApprovalStatusEnum.WITHDRAWN.getCode()) {
            throw new IllegalArgumentException("当前已有进行中或已通过的审批，无法重复提交；初审通过后请发起终审");
        }
        // 撤销终审后（状态 8 但当前轮次仍为终审轮 2）：初审结果已经通过且保留，不允许回到初审重新走一遍，
        // 只能重新发起终审。撤销初审（8 且轮次 1）仍按上方集合允许发起初审。
        if (inst != null && ApprovalStatusEnum.WITHDRAWN.getCode().equals(inst.getStatus())
                && inst.getCurrentRound() != null && inst.getCurrentRound() == 2) {
            throw new IllegalArgumentException("终审已撤销，初审结果保留，请重新发起终审");
        }

        Date now = new Date();
        if (inst == null) {
            inst = new ApprovalInstanceDO();
            inst.setBizType(bizType);
            inst.setBizId(bizId);
            inst.setApplicantCode(applicantCode);
            inst.setApplicantName(applicant.getUserName());
            inst.setCreateTime(now);
            inst.setDeleteFlag(false);
        }
        inst.setCurrentRound(1);
        inst.setStatus(ApprovalStatusEnum.INITIAL_REVIEW.getCode());
        inst.setUpdateTime(now);
        if (inst.getDbId() == null) {
            approvalInstanceMapper.insert(inst);
        } else {
            approvalInstanceMapper.updateById(inst);
        }

        // 日记：若申请人自身已是顶层（领队），其提交无上级审批人，直接置为已通过
        if (biz == ApprovalBizTypeEnum.DIARY) {
            List<ApproverStep> diaryChain = buildRoundApproverChain(1, bizType, applicantCode);
            if (diaryChain.isEmpty()) {
                inst.setStatus(ApprovalStatusEnum.APPROVED.getCode());
                updateBizStatus(bizType, bizId, ApprovalStatusEnum.APPROVED.getCode());
                saveLog(inst.getDbId(), applicantCode, applicant.getUserName(), ApprovalActionEnum.SUBMIT_INITIAL, null);
                notifyApplicant(inst, applicant, MessageTypeEnum.APPROVE, "您的日记已审批通过");
                approvalInstanceMapper.updateById(inst);
                return;
            }
        }

        // 清理本审批单旧节点（支持驳回后重新提交）
        approvalTaskMapper.delete(new LambdaQueryWrapper<ApprovalTaskDO>()
                .eq(ApprovalTaskDO::getInstanceId, inst.getDbId()));

        // 串行审批：仅创建并通知本轮第一个节点，其余节点在前序节点审批通过后再依次生成
        List<ApproverStep> chain = buildRoundApproverChain(1, bizType, applicantCode);
        validateApproverPresent(biz, chain);
        ApproverStep first = chain.get(0);
        approvalTaskMapper.insert(makeTask(inst.getDbId(), 1, first.nodeNo, first.approver, first.stageLabel, now));
        saveLog(inst.getDbId(), applicantCode, applicant.getUserName(), ApprovalActionEnum.SUBMIT_INITIAL, null);
        notifyApprover(first.approver, first.stageLabel, applicant, bizType, bizId);
        updateBizStatus(bizType, bizId, ApprovalStatusEnum.INITIAL_REVIEW.getCode());
    }

    @Override
    public void submitFinal(String bizType, String bizId, String applicantCode) {
        ApprovalInstanceDO inst = findInstance(bizType, bizId);
        if (inst == null) {
            throw new IllegalArgumentException("尚未发起初审，无法发起终审");
        }
        Integer cur = inst.getStatus();
        // 撤销终审后（状态 8 但轮次仍为终审轮 2）：初审结果保留，允许重新发起终审；
        // 撤销初审（8 且轮次 1）不在此列，仍须先完成初审。
        boolean finalWithdrawn = ApprovalStatusEnum.WITHDRAWN.getCode().equals(cur)
                && inst.getCurrentRound() != null && inst.getCurrentRound() == 2;
        if (!ApprovalStatusEnum.INITIAL_PASSED.getCode().equals(cur)
                && !ApprovalStatusEnum.FINAL_REJECTED.getCode().equals(cur)
                && !finalWithdrawn) {
            throw new IllegalArgumentException("仅“初审通过、待发起终审”“终审驳回”或“终审已撤销”后可发起终审");
        }
        UserInfoDO applicant = requireUser(applicantCode);
        RoleEnum opRoleEnum = RoleEnum.fromCode(applicant.getRole());
        boolean groupOrStudent = opRoleEnum == RoleEnum.GROUP_LEADER || opRoleEnum == RoleEnum.STUDENT;
        if (!applicantCode.equals(inst.getApplicantCode()) || !groupOrStudent) {
            throw new IllegalArgumentException("仅原申请人（组长或学生）可发起终审");
        }
        // 即使历史审批单是原申请人，也必须是该数据（探方负责人）本人，防止组长替组员发起终审
        assertBizOwner(inst.getBizType(), inst.getBizId(), applicant);
        Date now = new Date();
        inst.setCurrentRound(2);
        inst.setStatus(ApprovalStatusEnum.FINAL_REVIEW.getCode());
        inst.setUpdateTime(now);
        approvalInstanceMapper.updateById(inst);

        // 清理旧的终审轮节点（支持终审驳回后重新发起）
        approvalTaskMapper.delete(new LambdaQueryWrapper<ApprovalTaskDO>()
                .eq(ApprovalTaskDO::getInstanceId, inst.getDbId())
                .eq(ApprovalTaskDO::getRound, 2));

        // 串行审批：仅创建并通知本轮第一个节点，其余节点在前序节点审批通过后再依次生成
        List<ApproverStep> chain = buildRoundApproverChain(2, bizType, applicantCode);
        validateApproverPresent(ApprovalBizTypeEnum.getByCode(bizType), chain);
        ApproverStep first = chain.get(0);
        approvalTaskMapper.insert(makeTask(inst.getDbId(), 2, first.nodeNo, first.approver, first.stageLabel, now));
        saveLog(inst.getDbId(), applicantCode, applicant.getUserName(), ApprovalActionEnum.SUBMIT_FINAL, null);
        notifyApprover(first.approver, first.stageLabel, applicant, bizType, bizId);
        updateBizStatus(bizType, bizId, ApprovalStatusEnum.FINAL_REVIEW.getCode());
    }

    @Override
    public void approve(String taskId, String opinion, String operatorCode) {
        ApprovalTaskDO task = requireTask(taskId);
        if (!ApprovalTaskStatusEnum.PENDING.getCode().equals(task.getStatus())) {
            throw new IllegalArgumentException("该审批节点已处理");
        }
        UserInfoDO operator = requireUser(operatorCode);
        if (!operatorCode.equals(task.getApproverCode())) {
            throw new IllegalArgumentException("无权审批该节点");
        }
        Date now = new Date();
        task.setStatus(ApprovalTaskStatusEnum.APPROVED.getCode());
        task.setOpinion(opinion);
        task.setApproveTime(now);
        approvalTaskMapper.updateById(task);

        ApprovalInstanceDO inst = requireInstance(task.getInstanceId());
        ApprovalBizTypeEnum biz = ApprovalBizTypeEnum.getByCode(inst.getBizType());
        saveLog(inst.getDbId(), operatorCode, operator.getUserName(), ApprovalActionEnum.APPROVE, opinion);
        // 当前审批人已完成该节点：清除其对应业务的待办未读消息，避免串行链中残留未读（侧边栏徽标同步 -1）
        markTodoRead(inst.getBizId(), operatorCode);

        // 串行审批：推导本轮审批链，定位当前审批人位置；若存在下一节点则创建并通知，否则本轮走完
        List<ApproverStep> chain = buildRoundApproverChain(task.getRound(), inst.getBizType(), inst.getApplicantCode());
        int idx = -1;
        for (int i = 0; i < chain.size(); i++) {
            if (operatorCode.equals(chain.get(i).approver.getUserCode())) {
                idx = i;
                break;
            }
        }
        if (idx >= 0 && idx + 1 < chain.size()) {
            ApproverStep next = chain.get(idx + 1);
            approvalTaskMapper.insert(makeTask(inst.getDbId(), task.getRound(), next.nodeNo, next.approver, next.stageLabel, now));
            notifyApprover(next.approver, next.stageLabel, operator, inst.getBizType(), inst.getBizId());
            return;
        }

        // 兜底：审批链推导异常（如审批中组织架构调整）导致找不到当前位置时，仍按"是否存在其他待审批节点"判定是否轮转
        List<ApprovalTaskDO> pending = approvalTaskMapper.selectList(new LambdaQueryWrapper<ApprovalTaskDO>()
                .eq(ApprovalTaskDO::getInstanceId, inst.getDbId())
                .eq(ApprovalTaskDO::getRound, task.getRound())
                .eq(ApprovalTaskDO::getStatus, ApprovalTaskStatusEnum.PENDING.getCode())
                .orderByAsc(ApprovalTaskDO::getNodeNo));
        if (!pending.isEmpty()) {
            ApprovalTaskDO next = pending.get(0);
            UserInfoDO nextApprover = requireUser(next.getApproverCode());
            createMessage(nextApprover.getUserCode(), nextApprover.getUserName(), operatorCode, operator.getUserName(),
                    MessageTypeEnum.TODO, inst.getBizType(), inst.getBizId(),
                    "待审批：" + biz.getBizName(), "您有一条" + biz.getBizName() + "审批待处理（" + next.getStageLabel() + "）");
            return;
        }

        // 本轮已走完
        inst.setUpdateTime(now);
        if (task.getRound() == 1) {
            if (biz == ApprovalBizTypeEnum.DIARY) {
                inst.setStatus(ApprovalStatusEnum.APPROVED.getCode());
                updateBizStatus(inst.getBizType(), inst.getBizId(), ApprovalStatusEnum.APPROVED.getCode());
                notifyApplicant(inst, operator, MessageTypeEnum.APPROVE, "您的" + biz.getBizName() + "已审批通过");
            } else {
                inst.setStatus(ApprovalStatusEnum.INITIAL_PASSED.getCode());
                updateBizStatus(inst.getBizType(), inst.getBizId(), ApprovalStatusEnum.INITIAL_PASSED.getCode());
                notifyApplicant(inst, operator, MessageTypeEnum.SYSTEM, "您的" + biz.getBizName() + "初审已通过，请发起终审");
            }
        } else {
            inst.setStatus(ApprovalStatusEnum.APPROVED.getCode());
            updateBizStatus(inst.getBizType(), inst.getBizId(), ApprovalStatusEnum.APPROVED.getCode());
            notifyApplicant(inst, operator, MessageTypeEnum.APPROVE, "您的" + biz.getBizName() + "终审已通过");
        }
        approvalInstanceMapper.updateById(inst);
    }

    @Override
    public void reject(String taskId, String opinion, String operatorCode) {
        ApprovalTaskDO task = requireTask(taskId);
        if (!ApprovalTaskStatusEnum.PENDING.getCode().equals(task.getStatus())) {
            throw new IllegalArgumentException("该审批节点已处理");
        }
        UserInfoDO operator = requireUser(operatorCode);
        if (!operatorCode.equals(task.getApproverCode())) {
            throw new IllegalArgumentException("无权审批该节点");
        }
        Date now = new Date();
        task.setStatus(ApprovalTaskStatusEnum.REJECTED.getCode());
        task.setOpinion(opinion);
        task.setApproveTime(now);
        approvalTaskMapper.updateById(task);

        ApprovalInstanceDO inst = requireInstance(task.getInstanceId());
        ApprovalBizTypeEnum biz = ApprovalBizTypeEnum.getByCode(inst.getBizType());
        saveLog(inst.getDbId(), operatorCode, operator.getUserName(), ApprovalActionEnum.REJECT, opinion);
        // 当前审批人已处理该节点：清除其对应业务的待办未读消息
        markTodoRead(inst.getBizId(), operatorCode);

        inst.setUpdateTime(now);
        // 探方/遗迹均为两轮审批，驳回时区分「初审驳回(6)」「终审驳回(7)」；日记为单级审批，沿用通用「已驳回(5)」
        boolean twoStageBiz = ApprovalBizTypeEnum.TRENCH.getCode().equals(inst.getBizType())
                || ApprovalBizTypeEnum.RELIC.getCode().equals(inst.getBizType());
        if (task.getRound() == 1) {
            if (twoStageBiz) {
                // 探方/遗迹初审驳回：状态置“初审驳回”(6)，可重新发起初审
                inst.setStatus(ApprovalStatusEnum.INITIAL_REJECTED.getCode());
                updateBizStatus(inst.getBizType(), inst.getBizId(), ApprovalStatusEnum.INITIAL_REJECTED.getCode());
                notifyApplicant(inst, operator, MessageTypeEnum.REJECT, "您的" + biz.getBizName() + "初审未通过（初审驳回）：" + safe(opinion));
            } else {
                // 日记：沿用通用“已驳回”(5)，回到「保存」状态可重新发起
                inst.setStatus(ApprovalStatusEnum.REJECTED.getCode());
                updateBizStatus(inst.getBizType(), inst.getBizId(), ApprovalStatusEnum.REJECTED.getCode());
                notifyApplicant(inst, operator, MessageTypeEnum.REJECT, "您的" + biz.getBizName() + "初审未通过：" + safe(opinion));
            }
        } else {
            if (twoStageBiz) {
                // 探方/遗迹终审驳回：状态置“终审驳回”(7)，可重新发起终审（初审结果保留）
                inst.setStatus(ApprovalStatusEnum.FINAL_REJECTED.getCode());
                updateBizStatus(inst.getBizType(), inst.getBizId(), ApprovalStatusEnum.FINAL_REJECTED.getCode());
                notifyApplicant(inst, operator, MessageTypeEnum.REJECT, "您的" + biz.getBizName() + "终审未通过（终审驳回），请重新发起终审：" + safe(opinion));
            } else {
                // 日记为单级审批，不存在终审轮；此处仅作兜底
                inst.setStatus(ApprovalStatusEnum.REJECTED.getCode());
                updateBizStatus(inst.getBizType(), inst.getBizId(), ApprovalStatusEnum.REJECTED.getCode());
                notifyApplicant(inst, operator, MessageTypeEnum.REJECT, "您的" + biz.getBizName() + "审批未通过：" + safe(opinion));
            }
        }
        approvalInstanceMapper.updateById(inst);
    }

    @Override
    public void withdraw(String bizType, String bizId, String operatorCode) {
        // 撤销仅开放给探方/遗迹（两轮制、由申请人发起）：日记为单级审批，不支持由申请人中途撤销。
        // 探方与遗迹共用同一套撤销语义：作废待办 → 状态置「已撤销」(8) → 可编辑、可重新发起初审。
        boolean withdrawable = ApprovalBizTypeEnum.TRENCH.getCode().equals(bizType)
                || ApprovalBizTypeEnum.RELIC.getCode().equals(bizType);
        if (!withdrawable) {
            throw new IllegalArgumentException("仅探方/遗迹审批流可撤销");
        }
        ApprovalBizTypeEnum biz = ApprovalBizTypeEnum.getByCode(bizType);
        String bizName = biz != null ? biz.getBizName() : "业务";
        UserInfoDO operator = requireUser(operatorCode);
        int opRole = operator.getRole() == null ? -1 : operator.getRole().intValue();
        if (opRole != RoleEnum.GROUP_LEADER.getCode() && opRole != RoleEnum.STUDENT.getCode()) {
            throw new IllegalArgumentException("仅组长或学生角色可撤销审批流");
        }
        ApprovalInstanceDO inst = findInstance(bizType, bizId);
        if (inst == null) {
            throw new IllegalArgumentException("该" + bizName + "尚未发起审批，无法撤销");
        }
        Integer cur = inst.getStatus();
        if (!ApprovalStatusEnum.INITIAL_REVIEW.getCode().equals(cur)
                && !ApprovalStatusEnum.FINAL_REVIEW.getCode().equals(cur)) {
            throw new IllegalArgumentException("仅初审中/终审中的" + bizName + "可撤销审批流");
        }
        // 与发起终审一致：仅原申请人可撤销，避免他人越权撤回他人提交的审批
        if (!operatorCode.equals(inst.getApplicantCode())) {
            throw new IllegalArgumentException("仅原申请人可撤销该审批流");
        }
        // 撤销同样只允许「探方负责人 = 本人」的数据，组长不得撤销组员数据的审批流
        assertBizOwner(inst.getBizType(), inst.getBizId(), operator);

        Date now = new Date();
        // 1. 作废全部待审批节点：审批人待办列表与侧边栏未读徽标随之清空；已通过/已驳回节点保留作为历史记录
        approvalTaskMapper.delete(new LambdaQueryWrapper<ApprovalTaskDO>()
                .eq(ApprovalTaskDO::getInstanceId, inst.getDbId())
                .eq(ApprovalTaskDO::getStatus, ApprovalTaskStatusEnum.PENDING.getCode()));
        // 2. 清除该业务下所有待办类未读消息（不区分接收人），避免审批链残留未读
        markAllTodoRead(bizId);
        // 3. 审批单与业务对象状态同步置为「已撤销」(8)：可编辑。
        //    刻意不改动 currentRound：撤销初审(轮次1) 与 撤销终审(轮次2) 据此区分——
        //    撤销初审可重新发起初审；撤销终审时初审结果保留，只能重新发起终审。
        inst.setStatus(ApprovalStatusEnum.WITHDRAWN.getCode());
        inst.setUpdateTime(now);
        approvalInstanceMapper.updateById(inst);
        updateBizStatus(bizType, bizId, ApprovalStatusEnum.WITHDRAWN.getCode());
        saveLog(inst.getDbId(), operatorCode, operator.getUserName(), ApprovalActionEnum.WITHDRAW, "撤销审批流");
    }

    @Override
    public ApprovalDetailVO getDetail(String bizType, String bizId) {
        ApprovalInstanceDO inst = findInstance(bizType, bizId);
        if (inst == null) {
            return null;
        }
        List<ApprovalTaskDO> tasks = approvalTaskMapper.selectList(new LambdaQueryWrapper<ApprovalTaskDO>()
                .eq(ApprovalTaskDO::getInstanceId, inst.getDbId())
                .orderByAsc(ApprovalTaskDO::getRound).orderByAsc(ApprovalTaskDO::getNodeNo));
        List<ApprovalLogDO> logs = approvalLogMapper.selectList(new LambdaQueryWrapper<ApprovalLogDO>()
                .eq(ApprovalLogDO::getInstanceId, inst.getDbId())
                .orderByDesc(ApprovalLogDO::getCreateTime));
        ApprovalDetailVO vo = new ApprovalDetailVO();
        vo.setInstance(inst);
        vo.setTasks(tasks);
        vo.setLogs(logs);
        return vo;
    }

    @Override
    public List<ApprovalTodoVO> listTodo(String approverCode) {
        List<ApprovalTaskDO> pending = approvalTaskMapper.selectList(new LambdaQueryWrapper<ApprovalTaskDO>()
                .eq(ApprovalTaskDO::getApproverCode, approverCode)
                .eq(ApprovalTaskDO::getStatus, ApprovalTaskStatusEnum.PENDING.getCode())
                .orderByDesc(ApprovalTaskDO::getCreateTime));
        List<ApprovalTodoVO> result = new ArrayList<>();
        for (ApprovalTaskDO t : pending) {
            ApprovalInstanceDO inst = approvalInstanceMapper.selectById(t.getInstanceId());
            if (inst == null) {
                continue;
            }
            ApprovalBizTypeEnum biz = ApprovalBizTypeEnum.getByCode(inst.getBizType());
            ApprovalTodoVO vo = new ApprovalTodoVO();
            vo.setTaskId(t.getDbId());
            vo.setInstanceId(t.getInstanceId());
            vo.setBizType(inst.getBizType());
            vo.setBizTypeName(biz != null ? biz.getBizName() : inst.getBizType());
            vo.setBizId(inst.getBizId());
            vo.setApplicantName(inst.getApplicantName());
            vo.setStageLabel(t.getStageLabel());
            vo.setStatus(t.getStatus());
            vo.setStatusName(ApprovalTaskStatusEnum.getByCode(t.getStatus()) != null
                    ? ApprovalTaskStatusEnum.getByCode(t.getStatus()).getStatusName() : null);
            vo.setCreateTime(t.getCreateTime());
            // 遗迹类待办：回填探方号与遗迹号，供前端标题展示“探方号+遗迹号+初审/终审”
            if ("relic".equals(inst.getBizType())) {
                RelicInfoDO relic = relicInfoMapper.selectByDbId(inst.getBizId());
                if (relic != null) {
                    vo.setRelicCode(relic.getRelicCode());
                    vo.setTrenchCode(relic.getTrenchCode());
                }
            } else if ("diary".equals(inst.getBizType())) {
                // 日记类待办：回填日记日期，供前端标题展示“姓名+日记日期+日记审核”
                DiaryInfoDO diary = diaryInfoMapper.selectById(inst.getBizId());
                if (diary != null && diary.getDiaryDate() != null) {
                    vo.setDiaryDate(new java.text.SimpleDateFormat("yyyy-MM-dd").format(diary.getDiaryDate()));
                }
            }
            result.add(vo);
        }
        return result;
    }

    @Override
    public List<ApprovalInstanceDO> listDone(String applicantCode) {
        return approvalInstanceMapper.selectList(new LambdaQueryWrapper<ApprovalInstanceDO>()
                .eq(ApprovalInstanceDO::getApplicantCode, applicantCode)
                .orderByDesc(ApprovalInstanceDO::getCreateTime));
    }

    // ------------------------- 内部工具 -------------------------

    /**
     * 单轮审批节点（仅含审批人、环节标签与节点序号），用于按组织架构推导某一轮的串行审批链。
     * 审批链按角色由低到高排序：组长 → 指导老师 → 领队（日记仅组长）。
     */
    private static final class ApproverStep {
        final UserInfoDO approver;
        final String stageLabel;
        final int nodeNo;

        ApproverStep(UserInfoDO approver, String stageLabel, int nodeNo) {
            this.approver = approver;
            this.stageLabel = stageLabel;
            this.nodeNo = nodeNo;
        }
    }

    /**
     * 推导某一轮的串行审批链（仅推导，不入库；节点由调用方在前序节点审批通过后再逐个创建）。
     * <p>探方/遗迹两轮均为「组长 → 指导老师 → 领队」（任一角色在组织架构中缺失则跳过）；日记单级仅「组长」。</p>
     */
    private List<ApproverStep> buildRoundApproverChain(int round, String bizType, String applicantCode) {
        Map<String, UserInfoDO> byCode = userByCode();
        Map<String, String> parent = managerMap();
        List<ApproverStep> steps = new ArrayList<>();
        String prefix = round == 1 ? "初审" : "终审";
        if (ApprovalBizTypeEnum.TRENCH.getCode().equals(bizType) || ApprovalBizTypeEnum.RELIC.getCode().equals(bizType)) {
            // 组长：从申请人直属上级开始向上查找，避免“组长本人提交”时自审
            String groupStart = parent.get(applicantCode);
            UserInfoDO a0 = groupStart != null ? ancestorByRole(byCode, parent, groupStart, RoleEnum.GROUP_LEADER.getCode()) : null;
            if (a0 != null) {
                steps.add(new ApproverStep(a0, prefix + "-组长", steps.size() + 1));
            }
            UserInfoDO a1 = ancestorByRole(byCode, parent, applicantCode, RoleEnum.INSTRUCTOR.getCode());
            if (a1 != null) {
                steps.add(new ApproverStep(a1, prefix + "-指导老师", steps.size() + 1));
            }
            UserInfoDO a2 = ancestorByRole(byCode, parent, applicantCode, RoleEnum.TEAM_LEADER.getCode());
            if (a2 != null) {
                steps.add(new ApproverStep(a2, prefix + "-领队", steps.size() + 1));
            }
        } else {
            // 日记单轮多级审批：组长 → 指导老师 → 领队（按申请人角色由低到高推导，跳过申请人自身角色避免自审）。
            // 学生提交：组长 → 指导老师 → 领队；组长提交：指导老师 → 领队；指导老师提交：领队；领队提交：无上级（由调用方置为已通过）。
            String groupStart = parent.get(applicantCode);
            UserInfoDO a0 = groupStart != null ? ancestorByRole(byCode, parent, groupStart, RoleEnum.GROUP_LEADER.getCode()) : null;
            if (a0 != null && !a0.getUserCode().equals(applicantCode)) {
                steps.add(new ApproverStep(a0, "组长审批", steps.size() + 1));
            }
            UserInfoDO a1 = ancestorByRole(byCode, parent, applicantCode, RoleEnum.INSTRUCTOR.getCode());
            if (a1 != null && !a1.getUserCode().equals(applicantCode)) {
                steps.add(new ApproverStep(a1, "指导老师审批", steps.size() + 1));
            }
            UserInfoDO a2 = ancestorByRole(byCode, parent, applicantCode, RoleEnum.TEAM_LEADER.getCode());
            if (a2 != null && !a2.getUserCode().equals(applicantCode)) {
                steps.add(new ApproverStep(a2, "领队审批", steps.size() + 1));
            }
        }
        return steps;
    }

    private ApprovalTaskDO makeTask(String instanceId, int round, int nodeNo, UserInfoDO approver, String stageLabel, Date now) {
        ApprovalTaskDO t = new ApprovalTaskDO();
        t.setInstanceId(instanceId);
        t.setRound(round);
        t.setNodeNo(nodeNo);
        t.setApproverRole(approver.getRole());
        t.setApproverCode(approver.getUserCode());
        t.setApproverName(approver.getUserName());
        t.setStageLabel(stageLabel);
        t.setStatus(ApprovalTaskStatusEnum.PENDING.getCode());
        t.setCreateTime(now);
        t.setDeleteFlag(false);
        return t;
    }

    private void validateApproverPresent(ApprovalBizTypeEnum biz, List<ApproverStep> steps) {
        if (steps.isEmpty()) {
            String msg = biz == ApprovalBizTypeEnum.DIARY ? "未找到对应的组长审批人" : "未找到对应的指导老师/领队审批人，请检查组织架构";
            throw new IllegalArgumentException(msg);
        }
    }

    private void notifyApprover(UserInfoDO approver, String stageLabel, UserInfoDO applicant, String bizType, String bizId) {
        ApprovalBizTypeEnum biz = ApprovalBizTypeEnum.getByCode(bizType);
        createMessage(approver.getUserCode(), approver.getUserName(), applicant.getUserCode(), applicant.getUserName(),
                MessageTypeEnum.TODO, bizType, bizId, "待审批：" + (biz != null ? biz.getBizName() : bizType),
                "您有一条" + (biz != null ? biz.getBizName() : bizType) + "审批待处理（" + (stageLabel != null ? stageLabel : "") + "）");
    }

    private void notifyApplicant(ApprovalInstanceDO inst, UserInfoDO operator, MessageTypeEnum type, String content) {
        createMessage(inst.getApplicantCode(), inst.getApplicantName(), operator.getUserCode(), operator.getUserName(),
                type, inst.getBizType(), inst.getBizId(), "审批结果通知", content);
    }

    private void createMessage(String receiverCode, String receiverName, String senderCode, String senderName,
                               MessageTypeEnum type, String bizType, String bizId, String title, String content) {
        MessageDO m = new MessageDO();
        m.setReceiverCode(receiverCode);
        m.setReceiverName(receiverName);
        m.setSenderCode(senderCode);
        m.setSenderName(senderName);
        m.setType(type.getCode());
        m.setBizType(bizType);
        m.setBizId(bizId);
        m.setTitle(title);
        m.setContent(content);
        m.setReadFlag(MessageReadEnum.UNREAD.getCode());
        m.setCreateTime(new Date());
        m.setDeleteFlag(false);
        messageMapper.insert(m);
    }

    /**
     * 清除指定接收人某业务（BIZ_ID）下待办类（TYPE=TODO）的未读消息。
     * <p>审批节点被通过或驳回后调用：审批人本人对该业务的待办消息即视为已处理，避免串行链中残留未读。</p>
     */
    private void markTodoRead(String bizId, String receiverCode) {
        if (bizId == null || receiverCode == null) {
            return;
        }
        UpdateWrapper<MessageDO> wrapper = new UpdateWrapper<>();
        wrapper.eq("RECEIVER_CODE", receiverCode)
                .eq("BIZ_ID", bizId)
                .eq("TYPE", MessageTypeEnum.TODO.getCode())
                .set("READ_FLAG", MessageReadEnum.READ.getCode());
        messageMapper.update(null, wrapper);
    }

    /**
     * 清除某业务（BIZ_ID）下全部待办类（TYPE=TODO）未读消息，不区分接收人。
     * <p>撤销审批流时调用：整条串行审批链上的待办消息一并置为已读，侧边栏未读徽标同步归零。</p>
     */
    private void markAllTodoRead(String bizId) {
        if (bizId == null) {
            return;
        }
        UpdateWrapper<MessageDO> wrapper = new UpdateWrapper<>();
        wrapper.eq("BIZ_ID", bizId)
                .eq("TYPE", MessageTypeEnum.TODO.getCode())
                .set("READ_FLAG", MessageReadEnum.READ.getCode());
        messageMapper.update(null, wrapper);
    }

    private void saveLog(String instanceId, String operatorCode, String operatorName, ApprovalActionEnum action, String opinion) {        ApprovalLogDO log = new ApprovalLogDO();
        log.setInstanceId(instanceId);
        log.setOperatorCode(operatorCode);
        log.setOperatorName(operatorName);
        log.setAction(action.getCode());
        log.setOpinion(opinion);
        log.setCreateTime(new Date());
        log.setDeleteFlag(false);
        approvalLogMapper.insert(log);
    }

    private void updateBizStatus(String bizType, String bizId, Integer status) {
        if (ApprovalBizTypeEnum.TRENCH.getCode().equals(bizType)) {
            // 探方的业务标识使用 TRENCH_CODE（前端编辑页以探方编号作为唯一键）
            trenchInfoMapper.update(null, new UpdateWrapper<com.arch.nancheng.domain.trench.TrenchInfoDO>()
                    .eq("TRENCH_CODE", bizId).set("STATUS", status));
        } else if (ApprovalBizTypeEnum.RELIC.getCode().equals(bizType)) {
            relicInfoMapper.update(null, new UpdateWrapper<com.arch.nancheng.domain.relic.RelicInfoDO>()
                    .eq("DB_ID", bizId).set("STATUS", status));
        } else if (ApprovalBizTypeEnum.DIARY.getCode().equals(bizType)) {
            diaryInfoMapper.update(null, new UpdateWrapper<com.arch.nancheng.domain.diary.DiaryInfoDO>()
                    .eq("DB_ID", bizId).set("STATUS", status));
        }
    }

    /**
     * 校验探方/遗迹数据的「探方负责人」是否为当前操作人本人（2026-11-14 用户再次明确）。
     * <p>组长(3)/学生(4) 仅能编辑、发起审批、撤销审批自己负责的数据
     * （{@code trench_info.LEADER_CODE = 本人 USER_CODE}），绝不包含组员数据；领队(1) 不受限；
     * 指导老师(2) 及日记(diary) 等非探方/遗迹业务不适用此校验。</p>
     * <p>与 {@code DataPermissionService.canEdit} 口径一致：归属人取探方 LEADER_CODE，
     * 遗迹经 TRENCH_CODE 关联所属探方后取同一 LEADER_CODE。审批链原先只校验角色/原申请人，
     * 组长可对组员数据越权发起审批，故在 submitInitial/submitFinal/withdraw 三处统一补此守卫。</p>
     */
    private void assertBizOwner(String bizType, String bizId, UserInfoDO operator) {
        if (bizType == null || bizId == null || operator == null) {
            throw new IllegalArgumentException("业务数据或操作人缺失");
        }
        boolean trench = ApprovalBizTypeEnum.TRENCH.getCode().equals(bizType);
        boolean relic = ApprovalBizTypeEnum.RELIC.getCode().equals(bizType);
        if (!trench && !relic) {
            return; // 日记等业务不做归属校验
        }
        int role = operator.getRole() == null ? -1 : operator.getRole().intValue();
        if (role == RoleEnum.TEAM_LEADER.getCode()) {
            return; // 领队可操作全部数据
        }
        if (role != RoleEnum.GROUP_LEADER.getCode() && role != RoleEnum.STUDENT.getCode()) {
            throw new IllegalArgumentException("仅组长或学生可操作探方/遗迹审批");
        }
        String leaderCode = resolveLeaderCode(trench, bizId);
        if (leaderCode == null || leaderCode.trim().isEmpty()
                || operator.getUserCode() == null
                || !operator.getUserCode().trim().equals(leaderCode.trim())) {
            throw new IllegalArgumentException("仅探方负责人本人可对该数据发起/撤销审批，不能操作组员数据");
        }
    }

    /** 由审批业务标识解析所属探方负责人编码（探方 bizId=TRENCH_CODE；遗迹 bizId=DB_ID） */
    private String resolveLeaderCode(boolean trench, String bizId) {
        String trenchCode = bizId;
        if (!trench) {
            RelicInfoDO relic = relicInfoMapper.selectByDbId(bizId);
            if (relic == null || relic.getTrenchCode() == null) {
                return null;
            }
            trenchCode = relic.getTrenchCode();
        }
        // 必须用 .select 限定只查 LEADER_CODE：TrenchInfoDO 含 excaProcess 等字段，
        // MyBatis-Plus 全字段查询会自动生成 exca_process 列，而库中并无此列（会抛 BadSqlGrammarException）。
        com.arch.nancheng.domain.trench.TrenchInfoDO t = trenchInfoMapper.selectOne(
                new LambdaQueryWrapper<com.arch.nancheng.domain.trench.TrenchInfoDO>()
                        .select(com.arch.nancheng.domain.trench.TrenchInfoDO::getLeaderCode)
                        .eq(com.arch.nancheng.domain.trench.TrenchInfoDO::getTrenchCode, trenchCode)
                        .last("LIMIT 1"));
        return t == null ? null : t.getLeaderCode();
    }

    private ApprovalInstanceDO findInstance(String bizType, String bizId) {
        return approvalInstanceMapper.selectOne(new LambdaQueryWrapper<ApprovalInstanceDO>()
                .eq(ApprovalInstanceDO::getBizType, bizType)
                .eq(ApprovalInstanceDO::getBizId, bizId));
    }

    private ApprovalInstanceDO requireInstance(String instanceId) {
        ApprovalInstanceDO inst = approvalInstanceMapper.selectById(instanceId);
        if (inst == null || Boolean.TRUE.equals(inst.getDeleteFlag())) {
            throw new IllegalArgumentException("审批单不存在");
        }
        return inst;
    }

    private ApprovalTaskDO requireTask(String taskId) {
        ApprovalTaskDO task = approvalTaskMapper.selectById(taskId);
        if (task == null || Boolean.TRUE.equals(task.getDeleteFlag())) {
            throw new IllegalArgumentException("审批节点不存在");
        }
        return task;
    }

    private UserInfoDO requireUser(String userCode) {
        UserInfoDO u = userInfoManager.listUsers(null).stream()
                .filter(x -> userCode != null && userCode.equals(x.getUserCode())).findFirst().orElse(null);
        if (u == null) {
            throw new IllegalArgumentException("用户不存在：" + userCode);
        }
        return u;
    }

    private Map<String, UserInfoDO> userByCode() {
        Map<String, UserInfoDO> map = new HashMap<>();
        for (UserInfoDO u : userInfoManager.listUsers(null)) {
            if (u.getUserCode() != null) {
                map.put(u.getUserCode(), u);
            }
        }
        return map;
    }

    private Map<String, String> managerMap() {
        Map<String, String> map = new HashMap<>();
        for (UserInfoDO u : userInfoManager.listUsers(null)) {
            if (u.getUserCode() != null && u.getManagerCode() != null) {
                map.put(u.getUserCode(), u.getManagerCode());
            }
        }
        return map;
    }

    private UserInfoDO ancestorByRole(Map<String, UserInfoDO> byCode, Map<String, String> parent,
                                      String userCode, int roleCode) {
        String cur = userCode;
        int guard = 0;
        while (cur != null && guard++ < 20) {
            UserInfoDO u = byCode.get(cur);
            if (u == null) {
                break;
            }
            if (roleCode == u.getRole()) {
                return u;
            }
            cur = parent.get(cur);
        }
        return null;
    }

    private String safe(String s) {
        return StringUtils.hasText(s) ? s : "";
    }
}
