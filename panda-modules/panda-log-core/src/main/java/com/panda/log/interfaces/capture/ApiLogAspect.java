package com.panda.log.interfaces.capture;

import cn.dev33.satoken.exception.NotPermissionException;
import cn.hutool.core.util.IdUtil;
import com.panda.api.log.ApiLog;
import com.panda.api.log.LogActor;
import com.panda.api.log.LogActorProvider;
import com.panda.api.log.LogScope;
import com.panda.framework.web.ClientIpResolver;
import com.panda.framework.web.filter.TraceIdFilter;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Pointcut;
import org.aspectj.lang.reflect.MethodSignature;
import org.slf4j.MDC;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import java.lang.reflect.Method;
import java.time.LocalDateTime;
import java.util.HashMap;

/**
 * 统一日志记录切面
 * 仅负责 AOP 拦截与上下文采集，日志写入委托给 ApiLogAsyncWriter；
 * 当前登录者通过 LogActorProvider 契约获取，不依赖具体认证实现。
 */
@Slf4j
@Aspect
@Component
@Order(1)
public class ApiLogAspect {

    private final ClientIpResolver clientIpResolver;
    private final ObjectProvider<LogActorProvider> actorProviders;

    public ApiLogAspect(ClientIpResolver clientIpResolver, ObjectProvider<LogActorProvider> actorProviders) {
        this.clientIpResolver = clientIpResolver;
        this.actorProviders = actorProviders;
    }

    @Pointcut("execution(* com.panda.controller..*.*(..))")
    public void controllerPointcut() {}

    @Around("controllerPointcut()")
    public Object around(ProceedingJoinPoint joinPoint) throws Throwable {
        ApiLogContext context = createLogContext(joinPoint);
        if (context == null) {
            return joinPoint.proceed();
        }

        long startNanos = System.nanoTime();
        context.setStartTime(LocalDateTime.now());
        context.setTraceId(resolveTraceId());

        LogActor actor = resolveActor(context.getTraceId());
        if (actor.traceId() != null) {
            context.setTraceId(actor.traceId());
        }
        context.setUserId(actor.userId() == null ? null : String.valueOf(actor.userId()));
        context.setUsername(actor.username());
        context.setRealName(actor.realName());

        Object result = null;

        try {
            result = LogScope.call(actor, joinPoint::proceed);
            context.setSuccess(true);
        } catch (Throwable e) {
            context.setSuccess(false);
            context.setException(e);

            if (e instanceof NotPermissionException npe) {
                handlePermissionException(npe, context);
            }

            throw e;
        } finally {
            context.setEndTime(LocalDateTime.now());
            context.setDurationMs((System.nanoTime() - startNanos) / 1_000_000);
            context.setResult(result);
            ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attributes != null) {
                // 真实状态码与响应头要等全局异常处理结束后才确定，由 ApiLogCompletionFilter 补齐并触发写入
                attributes.getRequest().setAttribute(ApiLogContext.REQUEST_ATTRIBUTE, context);
            }
        }

        return result;
    }

    private ApiLogContext createLogContext(ProceedingJoinPoint joinPoint) {
        try {
            ServletRequestAttributes attributes =
                    (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attributes == null) {
                return null;
            }

            MethodSignature signature = (MethodSignature) joinPoint.getSignature();
            Method method = signature.getMethod();
            HttpServletRequest request = attributes.getRequest();

            ApiLogContext context = new ApiLogContext();
            context.setMethod(method);
            context.setApiLog(method.getAnnotation(ApiLog.class));
            context.setRequestArgs(joinPoint.getArgs());
            context.setRequestMethod(request.getMethod());
            context.setRequestUri(request.getRequestURI());
            context.setRequestUrl(request.getRequestURL().toString());
            context.setQueryString(request.getQueryString());
            context.setClientIp(clientIpResolver.resolve(request));
            context.setUserAgent(request.getHeader("User-Agent"));
            context.setRequestParameterMap(new HashMap<>(request.getParameterMap()));
            context.setRequestHeaders(extractHeaders(request));
            return context;
        } catch (Exception e) {
            log.debug("创建日志上下文失败: {}", e.getMessage());
            return null;
        }
    }

    private LogActor resolveActor(String traceId) {
        try {
            LogActorProvider provider = actorProviders.getIfAvailable();
            LogActor actor = provider == null ? null : provider.currentActor();
            if (actor != null) {
                return actor;
            }
        } catch (RuntimeException e) {
            log.debug("解析日志操作者失败: {}", e.getMessage());
        }
        return new LogActor(null, null, null, traceId);
    }

    private void handlePermissionException(NotPermissionException ex, ApiLogContext context) {
        log.warn("[权限异常] 用户: {}, 权限: {}, 请求: {} {}",
                context.getUsername(), ex.getPermission(),
                context.getRequestMethod(), context.getRequestUri());
        context.setPermissionException(ex);
    }

    private String resolveTraceId() {
        String traceId = MDC.get(TraceIdFilter.MDC_TRACE_ID_KEY);
        if (traceId != null) {
            return traceId;
        }
        return IdUtil.fastSimpleUUID();
    }

    private String extractHeaders(HttpServletRequest request) {
        StringBuilder sb = new StringBuilder();
        java.util.Iterator<String> headerNames = request.getHeaderNames().asIterator();
        while (headerNames.hasNext()) {
            String name = headerNames.next();
            sb.append(name).append(": ").append(request.getHeader(name)).append("\n");
        }
        return sb.toString().trim();
    }
}
