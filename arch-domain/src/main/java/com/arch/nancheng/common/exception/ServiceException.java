package com.arch.nancheng.common.exception;


import com.arch.nancheng.common.enums.ResultCodeEnum;

public class ServiceException extends AbstractException {

    public ServiceException() {
        super(ResultCodeEnum.SERVICE_ERROR, null, null);
    }

    public ServiceException(String message) {
        super(ResultCodeEnum.SERVICE_ERROR, message, null);
    }

    public ServiceException(ResultCodeEnum resultCode) {
        super(resultCode, resultCode.getMessage(), null);
    }

    public ServiceException(ResultCodeEnum resultCode, String message) {
        super(resultCode, message, null);
    }

}
