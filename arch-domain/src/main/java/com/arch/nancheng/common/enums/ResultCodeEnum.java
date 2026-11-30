package com.arch.nancheng.common.enums;

import lombok.Getter;

@Getter
public enum ResultCodeEnum {
    SUCCESS("00000", "成功"),
    FAILED("99999", "失败"),

    CLIENT_ERROR("A0001", "客户端错误"),
    USER_NOT_FOUND("A0010", "用户不存在"),
    USER_ALREADY_EXISTS("A0011", "用户已存在"),
    BAD_CREDENTIALS_EXPIRED("A0012", "用户认证异常"),

    SERVICE_ERROR("B0001", "系统内部错误"),
    SERVICE_TIMEOUT_ERROR("B0010", "系统执行超时"),

    REMOTE_ERROR("C0001", "第三方服务错误");

    /**
     * 错误码
     */
    private final String code;
    /**
     * 错误信息
     */
    private final String message;

    private ResultCodeEnum(String code, String message) {
        this.code = code;
        this.message = message;
    }

}
