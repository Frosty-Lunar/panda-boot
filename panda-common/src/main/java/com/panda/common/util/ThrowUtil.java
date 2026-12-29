package com.panda.common.util;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.StrUtil;
import com.panda.common.exception.BusinessException;
import com.panda.common.exception.ErrorCode;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import java.util.Collection;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * 异常抛出工具类
 * 提供便捷的条件异常抛出方法，支持多种数据类型和异常类型
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class ThrowUtil {

    // ==================== 条件异常抛出 ====================

    /**
     * 条件成立则抛出业务异常
     *
     * @param condition 判断条件
     * @param message 异常信息
     * @throws BusinessException 业务异常
     */
    public static void throwIf(boolean condition, String message) {
        if (condition) {
            throw new BusinessException(message);
        }
    }

    /**
     * 条件成立则抛出业务异常（带错误码）
     *
     * @param condition 判断条件
     * @param code 错误码
     * @param message 异常信息
     * @throws BusinessException 业务异常
     */
    public static void throwIf(boolean condition, Integer code, String message) {
        if (condition) {
            throw new BusinessException(code, message);
        }
    }

    /**
     * 条件成立则抛出业务异常（使用错误码枚举）
     *
     * @param condition 判断条件
     * @param errorCode 错误码枚举
     * @throws BusinessException 业务异常
     */
    public static void throwIf(boolean condition, ErrorCode errorCode) {
        if (condition) {
            throw new BusinessException(errorCode);
        }
    }

    /**
     * 条件成立则抛出指定异常
     *
     * @param condition 判断条件
     * @param exceptionSupplier 异常供应商
     * @param <X> 异常类型
     * @throws X 指定异常
     */
    public static <X extends Throwable> void throwIf(boolean condition, Supplier<? extends X> exceptionSupplier) throws X {
        if (condition) {
            X exception = exceptionSupplier.get();
            throw exception;
        }
    }

    // ==================== 直接异常抛出 ====================

    /**
     * 直接抛出业务异常
     *
     * @param message 异常信息
     * @throws BusinessException 业务异常
     */
    public static void throwException(String message) {
        throw new BusinessException(message);
    }

    /**
     * 直接抛出业务异常（带错误码）
     *
     * @param code 错误码
     * @param message 异常信息
     * @throws BusinessException 业务异常
     */
    public static void throwException(Integer code, String message) {
        throw new BusinessException(code, message);
    }

    /**
     * 直接抛出业务异常（使用错误码枚举）
     *
     * @param errorCode 错误码枚举
     * @throws BusinessException 业务异常
     */
    public static void throwException(ErrorCode errorCode) {
        throw new BusinessException(errorCode);
    }

    /**
     * 直接抛出指定异常
     *
     * @param exceptionSupplier 异常供应商
     * @param <X> 异常类型
     * @throws X 指定异常
     */
    public static <X extends Throwable> void throwException(Supplier<? extends X> exceptionSupplier) throws X {
        X exception = exceptionSupplier.get();
        throw exception;
    }

    // ==================== 空值检查 ====================

    /**
     * 对象为null则抛出异常
     *
     * @param object 待检查对象
     * @param message 异常信息
     * @param <T> 对象类型
     * @return 非null的对象
     * @throws BusinessException 业务异常
     */
    public static <T> T requireNonNull(T object, String message) {
        if (Objects.isNull(object)) {
            throw new BusinessException(message);
        }
        return object;
    }

    /**
     * 对象为null则抛出异常（使用错误码）
     *
     * @param object 待检查对象
     * @param errorCode 错误码枚举
     * @param <T> 对象类型
     * @return 非null的对象
     * @throws BusinessException 业务异常
     */
    public static <T> T requireNonNull(T object, ErrorCode errorCode) {
        if (Objects.isNull(object)) {
            throw new BusinessException(errorCode);
        }
        return object;
    }

    /**
     * 对象为null则抛出异常（兼容旧方法）
     *
     * @param object 待检查对象
     * @param message 异常信息
     * @throws BusinessException 业务异常
     * @deprecated 使用 {@link #requireNonNull(Object, String)} 替代
     */
    @Deprecated
    public static void throwIfNull(Object object, String message) {
        requireNonNull(object, message);
    }

    /**
     * 对象不为null则抛出异常
     *
     * @param object 待检查对象
     * @param message 异常信息
     * @throws BusinessException 业务异常
     */
    public static void throwIfNotNull(Object object, String message) {
        if (Objects.nonNull(object)) {
            throw new BusinessException(message);
        }
    }

    // ==================== 字符串检查 ====================

    /**
     * 字符串为空或null则抛出异常
     *
     * @param str 待检查字符串
     * @param message 异常信息
     * @return 非空字符串
     * @throws BusinessException 业务异常
     */
    public static String requireNonBlank(String str, String message) {
        if (StrUtil.isBlank(str)) {
            throw new BusinessException(message);
        }
        return str;
    }

    /**
     * 字符串为空或null则抛出异常（使用错误码）
     *
     * @param str 待检查字符串
     * @param errorCode 错误码枚举
     * @return 非空字符串
     * @throws BusinessException 业务异常
     */
    public static String requireNonBlank(String str, ErrorCode errorCode) {
        if (StrUtil.isBlank(str)) {
            throw new BusinessException(errorCode);
        }
        return str;
    }

    /**
     * 字符串为空则抛出异常（兼容旧方法）
     *
     * @param obj 对象
     * @param message 异常信息
     */
    public static void throwIfEmpty(Object obj, String message) {
        if (ObjUtil.isEmpty(obj)) {
            throw new BusinessException(message);
        }
    }

    /**
     * 字符串不为空则抛出异常
     *
     * @param str 待检查字符串
     * @param message 异常信息
     * @throws BusinessException 业务异常
     */
    public static void throwIfNotBlank(String str, String message) {
        if (StrUtil.isNotBlank(str)) {
            throw new BusinessException(message);
        }
    }

    // ==================== 集合检查 ====================

    /**
     * 集合为空或null则抛出异常
     *
     * @param collection 待检查集合
     * @param message 异常信息
     * @param <T> 集合类型
     * @return 非空集合
     * @throws BusinessException 业务异常
     */
    public static <T extends Collection<?>> T requireNonEmpty(T collection, String message) {
        if (CollUtil.isEmpty(collection)) {
            throw new BusinessException(message);
        }
        return collection;
    }

    /**
     * 集合为空或null则抛出异常（使用错误码）
     *
     * @param collection 待检查集合
     * @param errorCode 错误码枚举
     * @param <T> 集合类型
     * @return 非空集合
     * @throws BusinessException 业务异常
     */
    public static <T extends Collection<?>> T requireNonEmpty(T collection, ErrorCode errorCode) {
        if (CollUtil.isEmpty(collection)) {
            throw new BusinessException(errorCode);
        }
        return collection;
    }

    /**
     * 集合不为空则抛出异常
     *
     * @param collection 待检查集合
     * @param message 异常信息
     * @throws BusinessException 业务异常
     */
    public static void throwIfNotEmpty(Collection<?> collection, String message) {
        if (CollUtil.isNotEmpty(collection)) {
            throw new BusinessException(message);
        }
    }

    // ==================== 数值检查 ====================

    /**
     * 数值为负数则抛出异常
     *
     * @param number 待检查数值
     * @param message 异常信息
     * @return 非负数值
     * @throws BusinessException 业务异常
     */
    public static int requireNonNegative(int number, String message) {
        if (number < 0) {
            throw new BusinessException(message);
        }
        return number;
    }

    /**
     * 数值为负数或零则抛出异常
     *
     * @param number 待检查数值
     * @param message 异常信息
     * @return 正数值
     * @throws BusinessException 业务异常
     */
    public static int requirePositive(int number, String message) {
        if (number <= 0) {
            throw new BusinessException(message);
        }
        return number;
    }

    /**
     * 数值超出范围则抛出异常
     *
     * @param number 待检查数值
     * @param min 最小值（包含）
     * @param max 最大值（包含）
     * @param message 异常信息
     * @return 范围内的数值
     * @throws BusinessException 业务异常
     */
    public static int requireInRange(int number, int min, int max, String message) {
        if (number < min || number > max) {
            throw new BusinessException(message);
        }
        return number;
    }
}
