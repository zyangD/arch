package com.arch.nancheng.common.enums;

import lombok.Getter;

/**
 * 消息类型枚举（消息中心 {@code message.TYPE}）
 * <p>待办由审批事件驱动生成；审批通过/驳回也会向申请人推送结果消息。</p>
 */
@Getter
public enum MessageTypeEnum {

    /** 待办（有审批任务待我处理） */
    TODO("TODO", "待办"),
    /** 审批通过结果通知（发给申请人） */
    APPROVE("APPROVE", "审批通过"),
    /** 审批驳回结果通知（发给申请人） */
    REJECT("REJECT", "审批驳回"),
    /** 系统消息 */
    SYSTEM("SYSTEM", "系统");

    private final String code;
    private final String typeName;

    MessageTypeEnum(String code, String typeName) {
        this.code = code;
        this.typeName = typeName;
    }

    public static MessageTypeEnum getByCode(String code) {
        if (code == null) {
            return null;
        }
        for (MessageTypeEnum e : values()) {
            if (e.code.equals(code)) {
                return e;
            }
        }
        return null;
    }
}
