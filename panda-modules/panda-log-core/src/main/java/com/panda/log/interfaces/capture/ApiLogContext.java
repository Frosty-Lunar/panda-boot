package com.panda.log.interfaces.capture;

import cn.dev33.satoken.exception.NotPermissionException;
import com.panda.api.log.ApiLog;
import lombok.Data;
import java.lang.reflect.Method;
import java.time.LocalDateTime;
import java.util.Map;

/**
 * API 日志上下文数据载体
 * 在 HTTP 线程中采集，传递给异步写入器
 *
 * @author Panda
 */
@Data
public class ApiLogContext {

    /**
     * 请求属性键：切面在 finally 中暂存上下文，由 ApiLogCompletionFilter 在全局异常处理完成后补齐响应信息并触发写入
     */
    public static final String REQUEST_ATTRIBUTE = "API_LOG_CONTEXT";

    private Method method;
    private ApiLog apiLog;
    private Object[] requestArgs;

    private Integer responseStatus;
    private String requestMethod;
    private String requestUri;
    private String requestUrl;
    private String queryString;
    private String clientIp;
    private String userAgent;
    private Map<String, String[]> requestParameterMap;
    private String requestHeaders;
    private String responseHeaders;

    private String traceId;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    /**
     * 耗时（毫秒），由切面用 System.nanoTime 单调时钟计算，避免 NTP 校时导致时长异常
     */
    private long durationMs;

    private String userId;
    private String username;
    private String realName;

    private boolean success;
    private Object result;
    private Throwable exception;
    private NotPermissionException permissionException;
}
