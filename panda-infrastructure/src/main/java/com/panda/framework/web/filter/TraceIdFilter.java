package com.panda.framework.web.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * 链路追踪 ID 过滤器
 * <p>
 * 统一管理 MDC 中 traceId 的生命周期：优先复用调用方传入的 X-Trace-Id，否则生成新的追踪 ID，
 * 并通过响应头回传给调用方；请求结束后清理 MDC，避免线程复用导致追踪 ID 串号。
 *
 * @author panda
 */
@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class TraceIdFilter extends OncePerRequestFilter {

    public static final String MDC_TRACE_ID_KEY = "traceId";
    public static final String TRACE_ID_HEADER = "X-Trace-Id";

    private static final Pattern VALID_TRACE_ID = Pattern.compile("^[A-Za-z0-9_.-]{1,64}$");

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String traceId = normalize(request.getHeader(TRACE_ID_HEADER));
        if (traceId == null) {
            traceId = generateTraceId();
        }
        MDC.put(MDC_TRACE_ID_KEY, traceId);
        response.setHeader(TRACE_ID_HEADER, traceId);
        try {
            filterChain.doFilter(request, response);
        } finally {
            MDC.remove(MDC_TRACE_ID_KEY);
        }
    }

    private String normalize(String candidate) {
        if (candidate == null || candidate.isBlank()) {
            return null;
        }
        candidate = candidate.trim();
        return VALID_TRACE_ID.matcher(candidate).matches() ? candidate : null;
    }

    private String generateTraceId() {
        return UUID.randomUUID().toString().replace("-", "");
    }
}
