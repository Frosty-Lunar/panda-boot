package com.panda.log.job;

import com.panda.api.log.SystemLogMaintenanceApi;
import com.panda.job.framework.LogRetentionDays;
import com.panda.job.framework.SystemJobHandler;
import com.panda.job.framework.SystemJobHandlerDefinition;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
@SystemJobHandlerDefinition(
        group = "日志清理",
        name = "loginLogCleanHandler",
        description = "按 retainDays 参数清理过期登录日志"
)
public class LoginLogCleanJobHandler implements SystemJobHandler {
    private static final int DEFAULT_RETAIN_DAYS = 90;

    private final SystemLogMaintenanceApi systemLogMaintenanceApi;

    @Override
    public void execute(long jobId, Map<String, Object> params) {
        int retainDays = resolveRetainDays(params);
        int count = systemLogMaintenanceApi.cleanExpiredLoginLogs(retainDays);
        log.info("登录日志清理任务执行完成，jobId={}, retainDays={}, count={}", jobId, retainDays, count);
    }

    private int resolveRetainDays(Map<String, Object> params) {
        return LogRetentionDays.resolve(params, DEFAULT_RETAIN_DAYS);
    }
}
