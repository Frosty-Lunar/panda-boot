package com.panda.log.interfaces.capture;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;
import java.util.StringJoiner;

/**
 * 接口日志收尾过滤器
 * <p>
 * 真实的 HTTP 状态码（含全局异常处理器映射出的 4xx/5xx）要等整条调用链结束后才确定，
 * 因此由本过滤器在链路末尾补齐响应状态码与响应头，并触发异步写入。
 * 上下文由 ApiLogAspect 暂存在请求属性中，未经过切面的请求（静态资源等）不会被写入。
 *
 * @author panda
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
@RequiredArgsConstructor
public class ApiLogCompletionFilter extends OncePerRequestFilter {

    private final ApiLogAsyncWriter apiLogAsyncWriter;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        try {
            filterChain.doFilter(request, response);
        } finally {
            ApiLogContext context = (ApiLogContext) request.getAttribute(ApiLogContext.REQUEST_ATTRIBUTE);
            if (context != null) {
                // 移除属性保证 ERROR/FORWARD 等二次分发不会重复写入
                request.removeAttribute(ApiLogContext.REQUEST_ATTRIBUTE);
                context.setResponseStatus(response.getStatus());
                context.setResponseHeaders(extractResponseHeaders(response));
                apiLogAsyncWriter.writeAsync(context);
            }
        }
    }

    private String extractResponseHeaders(HttpServletResponse response) {
        StringJoiner joiner = new StringJoiner("\n");
        for (String name : response.getHeaderNames()) {
            joiner.add(name + ": " + response.getHeader(name));
        }
        return joiner.toString();
    }
}
