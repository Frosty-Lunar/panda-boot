package com.panda.api.log;

import java.lang.annotation.*;

/**
 * 接口日志记录注解
 * 用于标记需要记录日志的接口方法
 *
 * @author panda
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface ApiLog {

    /**
     * 接口描述
     */
    String value() default "";

    /**
     * 是否记录请求参数
     */
    boolean recordRequestParams() default true;

    /**
     * 是否记录请求体
     */
    boolean recordRequestBody() default true;

    /**
     * 是否记录响应体
     */
    boolean recordResponseBody() default true;

    /**
     * 是否记录请求头
     */
    boolean recordRequestHeaders() default false;

    /**
     * 是否记录响应头
     */
    boolean recordResponseHeaders() default false;

    /**
     * 敏感字段，记录时会被脱敏处理
     */
    String[] sensitiveFields() default {"password", "pwd", "token", "secret", "key"};
}
