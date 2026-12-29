package com.panda.common.exception;

import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 业务逻辑异常 Exception
 */
@EqualsAndHashCode(callSuper = true)
@Data
public final class BusinessException extends RuntimeException {
    /**
     * 业务错误码
     */
    private Integer code = 500;

    /**
     * 错误提示
     */
    private String message;

    public BusinessException(String message) {
        this.message = message;
    }

    public BusinessException(Integer code) {
        this.code = code;
        this.message = "未知异常";
    }

    public BusinessException(ErrorCode errorCode) {
        this.code = errorCode.getCode();
        this.message = errorCode.getMessage();
    }

    public BusinessException(Integer code, String message) {
        this.code = code;
        this.message = message;
    }
}
