package com.arch.nancheng.common.enums;

import lombok.Getter;

/**
 * 审批节点（任务）状态枚举
 * <p>对应 {@code approval_task.STATUS}：当前节点是待审批、已通过还是已驳回。</p>
 */
@Getter
public enum ApprovalTaskStatusEnum {

    /** 0 - 待审批 */
    PENDING(0, "待审批"),
    /** 1 - 已通过 */
    APPROVED(1, "已通过"),
    /** 2 - 已驳回 */
    REJECTED(2, "已驳回");

    private final Integer code;
    private final String statusName;

    ApprovalTaskStatusEnum(Integer code, String statusName) {
        this.code = code;
        this.statusName = statusName;
    }

    public static ApprovalTaskStatusEnum getByCode(Integer code) {
        if (code == null) {
            return null;
        }
        for (ApprovalTaskStatusEnum e : values()) {
            if (e.code.equals(code)) {
                return e;
            }
        }
        return null;
    }
}
