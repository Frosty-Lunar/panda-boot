package com.panda.common.result;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 统一API响应结果对象
 */
@Data
public class CommonResult<T> {
    @Schema(description = "返回码")
    private Integer code;
    @Schema(description = "提示语")
    private String message;
    @Schema(description = "数据源")
    private T data;

    public CommonResult(int code, T data, String message) {
        this.code = code;
        this.data = data;
        this.message = message;
    }

    /**
     * 成功操作
     *
     * @param code code
     * @param data 返回数据
     * @param message message 信息
     * @return {@link CommonResult}
     */
    public static <T> CommonResult<T> success(Integer code, T data, String message) {
        return new CommonResult<>(code, data, message);
    }

    /**
     * 成功操作
     *
     * @param message message 信息
     * @param data    返回数据
     * @return {@link CommonResult}
     */
    public static <T> CommonResult<T> success(String message, T data) {
        return success(CommonResultCode.SUCCESS.getCode(), data, message);
    }

    /**
     * 成功操作
     *
     * @param message message 信息
     * @return {@link CommonResult}
     */
    public static <T> CommonResult<T> success(String message) {
        return success(CommonResultCode.SUCCESS.getCode(), null, message);
    }

    /**
     * 返回数据
     *
     * @param data – 返回数据
     * @return {@link CommonResult}
     */
    public static <T> CommonResult<T> data(T data) {
        if (null == data) {
            return status(false);
        }
        return success(CommonResultCode.SUCCESS.getCode(), data, CommonResultCode.SUCCESS.getMessage());
    }

    /**
     * 成功操作
     *
     * @return {@link CommonResult}
     */
    public static <T> CommonResult<T> success() {
        return success(CommonResultCode.SUCCESS.getCode(), null, CommonResultCode.SUCCESS.getMessage());
    }


    /**
     * 失败操作
     *
     * @param code code
     * @param message message 信息
     * @param data 返回数据
     * @return {@link CommonResult}
     */
    public static <T> CommonResult<T> failure(int code, String message, T data) {
        return new CommonResult<>(code, data, message);
    }

    /**
     * 失败操作
     *
     * @param code    code
     * @param message message 信息
     * @return {@link CommonResult}
     */
    public static <T> CommonResult<T> failure(int code, String message) {
        return failure(code, message, null);
    }

    /**
     * 失败操作
     *
     * @param resultCode resultCode
     * @return {@link CommonResult}
     */
    public static <T> CommonResult<T> failure(CommonResultCode resultCode) {
        return failure(resultCode.getCode(), resultCode.getMessage(), null);
    }

    /**
     * 失败操作
     *
     * @param message message 信息
     * @return {@link CommonResult}
     */
    public static <T> CommonResult<T> failure(String message) {
        return failure(CommonResultCode.BAD_REQUEST.getCode(), message, null);
    }

    /**
     * 根据状态判断返回不同的回执对象
     *
     * @param status 状态
     * @return {@link CommonResult}
     *
     */
    public static <T> CommonResult<T> status(boolean status) {
        return status ? success() : failure(CommonResultCode.BAD_REQUEST.getMessage());
    }

    /**
     * 根据状态判断返回不同的回执对象
     *
     * @param status 状态
     * @param message message 信息
     * @return {@link CommonResult}
     *
     */
    public static <T> CommonResult<T> status(boolean status, String message) {
        return status ? success(message) : failure(CommonResultCode.BAD_REQUEST.getMessage());
    }
}
