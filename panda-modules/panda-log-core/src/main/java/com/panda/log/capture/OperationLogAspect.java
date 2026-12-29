package com.panda.log.capture;

import com.panda.api.log.LogAuditApi;
import com.panda.api.log.OperationLog;
import com.panda.api.log.OperationLog;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.Map;

@Aspect
@Component
@Order(Ordered.LOWEST_PRECEDENCE - 100)
public class OperationLogAspect {
    private final LogAuditApi audit;

    public OperationLogAspect(LogAuditApi audit) {
        this.audit = audit;
    }

    @Around("@annotation(operation)")
    public Object record(ProceedingJoinPoint invocation, OperationLog operation) throws Throwable {
        Object result = invocation.proceed();
        if (Boolean.FALSE.equals(result)) {
            return result;
        }
        Object[] arguments = invocation.getArgs();
        String id = null;
        int index = operation.idArgument();
        if (index >= 0 && index < arguments.length) {
            id = switch (arguments[index]) {
                case Long value -> Long.toString(value);
                case Integer value -> Integer.toString(value);
                case String value -> value;
                case null, default -> null;
            };
        }
        audit.operation(operation.businessType(), id, operation.action(), Map.of());
        return result;
    }
}
