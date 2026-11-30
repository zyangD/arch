package com.arch.nancheng.common.exception;


import com.arch.nancheng.common.enums.ResultCodeEnum;

public class ClientException extends AbstractException {

    public ClientException() {
        super(ResultCodeEnum.CLIENT_ERROR, null, null);
    }

    public ClientException(String message) {
        super(ResultCodeEnum.CLIENT_ERROR, message, null);
    }

    public ClientException(ResultCodeEnum resultCode) {
        super(resultCode, resultCode.getMessage(), null);
    }

    public ClientException(ResultCodeEnum resultCode, String message) {
        super(resultCode, message, null);
    }

}
