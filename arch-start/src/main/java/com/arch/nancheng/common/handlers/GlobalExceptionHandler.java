package com.arch.nancheng.common.handlers;

import com.arch.nancheng.common.enums.ResultCodeEnum;
import com.arch.nancheng.common.exception.AbstractException;
import com.arch.nancheng.common.response.Result;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.util.Optional;

/**
 * 全局异常处理
 * @author biyelei
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    // 处理参数验证异常
    @SneakyThrows
    @ExceptionHandler(value = MethodArgumentNotValidException.class)
    public Result<Void> handleValidException(HttpServletRequest request, MethodArgumentNotValidException ex) {
        BindingResult bindingResult = ex.getBindingResult();
        FieldError firstFieldError = bindingResult.getFieldErrors().stream().findFirst().orElse(null);
        String exceptionStr = Optional.ofNullable(firstFieldError)
                .map(FieldError::getDefaultMessage)
                .orElse("");
        log.info("[{}] {} [ex] {}", request.getMethod(), request.getRequestURI(), exceptionStr);
        return Result.failed(ResultCodeEnum.CLIENT_ERROR, exceptionStr);
    }

    // 处理自定义异常
    @ExceptionHandler(value = {AbstractException.class})
    public Result<Void> handleAbstractException(HttpServletRequest request, AbstractException ex) {
        String exceptionStr = ex.getMessage();
        log.info("[{}] {} [ex] {}", request.getMethod(), request.getRequestURI(), exceptionStr);
        return Result.failed(ex.getCode(), exceptionStr);
    }

    // 处理业务参数校验异常（IllegalArgumentException）：透传异常消息，便于前端精准提示（如“遗迹编号重复”/“XX 不能为空”等），
    // 避免落到通用 Exception 处理器被吞成“操作失败”而丢失具体文案
    @ExceptionHandler(value = IllegalArgumentException.class)
    public Result<Void> handleIllegalArgumentException(HttpServletRequest request, IllegalArgumentException ex) {
        String msg = ex.getMessage();
        log.info("[{}] {} [IllegalArgumentException] {}", request.getMethod(), request.getRequestURI(), msg);
        return Result.failed(ResultCodeEnum.CLIENT_ERROR, msg);
    }

    // 处理Throwable
    @ExceptionHandler(value = Throwable.class)
    public Result<Void> handleThrowable(HttpServletRequest request, HttpServletResponse response, Throwable throwable) {
        log.error("[{}] {}", request.getMethod(), request.getRequestURI(), throwable);
        // 响应已提交（如文件下载已写出部分字节）时不能再写 JSON，否则抛 IllegalStateException
        if (response != null && response.isCommitted()) {
            return null;
        }
        return Result.failed(ResultCodeEnum.FAILED);
    }

    // 处理Exception
    @ExceptionHandler(value = Exception.class)
    public Result<Void> handleException(HttpServletRequest request, HttpServletResponse response, Exception e) {
        log.error("[{}] {}", request.getMethod(), request.getRequestURI(), e);
        if (response != null && response.isCommitted()) {
            return null;
        }
        return Result.failed(ResultCodeEnum.FAILED);
    }
}
