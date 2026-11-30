package com.arch.nancheng.common.exception;

import com.arch.nancheng.common.enums.ResultCodeEnum;
import lombok.Getter;

import java.util.Optional;

@Getter
public abstract class AbstractException extends RuntimeException {

    private final String code;
    private final String message;

    public AbstractException(ResultCodeEnum resultCode, String message, Throwable throwable) {
        super(message, throwable);
        this.code = resultCode.getCode();
        this.message = Optional.ofNullable(message).orElse(resultCode.getMessage());
    }
}
