package com.arch.nancheng.common.enums;

import lombok.Getter;

/**
 * 审批操作动作枚举（写入审批流水 {@code approval_log.ACTION}）
 */
@Getter
public enum ApprovalActionEnum {

    /** 发起初审 */
    SUBMIT_INITIAL("SUBMIT_INITIAL", "发起初审"),
    /** 发起终审 */
    SUBMIT_FINAL("SUBMIT_FINAL", "发起终审"),
    /** 审批通过 */
    APPROVE("APPROVE", "通过"),
    /** 审批驳回 */
    REJECT("REJECT", "驳回"),
    /** 撤销审批流（申请人主动撤销，仅探方初审中/终审中可用） */
    WITHDRAW("WITHDRAW", "撤销审批");

    private final String code;
    private final String actionName;

    ApprovalActionEnum(String code, String actionName) {
        this.code = code;
        this.actionName = actionName;
    }

    public static ApprovalActionEnum getByCode(String code) {
        if (code == null) {
            return null;
        }
        for (ApprovalActionEnum e : values()) {
            if (e.code.equals(code)) {
                return e;
            }
        }
        return null;
    }
}
