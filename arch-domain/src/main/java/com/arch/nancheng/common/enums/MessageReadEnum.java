package com.arch.nancheng.common.enums;

import lombok.Getter;

/**
 * 消息已读状态枚举（消息中心 {@code message.READ_FLAG}）
 */
@Getter
public enum MessageReadEnum {

    /** 0 - 未读 */
    UNREAD(0, "未读"),
    /** 1 - 已读 */
    READ(1, "已读");

    private final Integer code;
    private final String readName;

    MessageReadEnum(Integer code, String readName) {
        this.code = code;
        this.readName = readName;
    }

    public static MessageReadEnum getByCode(Integer code) {
        if (code == null) {
            return null;
        }
        for (MessageReadEnum e : values()) {
            if (e.code.equals(code)) {
                return e;
            }
        }
        return null;
    }
}
