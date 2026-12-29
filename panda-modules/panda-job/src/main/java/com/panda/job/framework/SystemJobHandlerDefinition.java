package com.panda.job.framework;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 标注定时任务处理器的元信息（分组、处理器名称、描述），供任务管理界面展示与选择。
 */
@Documented
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface SystemJobHandlerDefinition {

    String group();

    String name();

    String description() default "";
}
