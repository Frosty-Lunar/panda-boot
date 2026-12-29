package com.panda.common.exception;

import lombok.Data;

/**
 * 错误码对象
 */
@Data
public class ErrorCode {
    private Integer code;
    private String message;
}
