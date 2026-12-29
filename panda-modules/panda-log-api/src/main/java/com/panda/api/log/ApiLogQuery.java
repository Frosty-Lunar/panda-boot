package com.panda.api.log;

import com.panda.common.query.AdvancedQuery;

import java.time.LocalDateTime;

public record ApiLogQuery(
        int pageNo, int pageSize, String traceId, String username, String apiName,
        String requestMethod, String requestUrl, String clientIp, Integer success,
        LocalDateTime startTimeBegin, LocalDateTime startTimeEnd, Long durationMin, Long durationMax,
        AdvancedQuery advancedQuery) {
    public ApiLogQuery {
        if (pageNo < 1 || pageSize < 1) {
            throw new IllegalArgumentException("Page number and size must be positive");
        }
    }

    /** 不传高级查询时的常用构造：保持原有调用点不变 */
    public ApiLogQuery(int pageNo, int pageSize, String traceId, String username, String apiName,
                       String requestMethod, String requestUrl, String clientIp, Integer success,
                       LocalDateTime startTimeBegin, LocalDateTime startTimeEnd,
                       Long durationMin, Long durationMax) {
        this(pageNo, pageSize, traceId, username, apiName, requestMethod, requestUrl, clientIp,
                success, startTimeBegin, startTimeEnd, durationMin, durationMax, null);
    }
}
