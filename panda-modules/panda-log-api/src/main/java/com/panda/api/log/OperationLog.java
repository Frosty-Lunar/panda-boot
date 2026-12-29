package com.panda.api.log;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Records metadata only. Use LogAuditApi explicitly for structured, sanitized business details. */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface OperationLog {
    String businessType();
    String action();
    int idArgument() default -1;
}
