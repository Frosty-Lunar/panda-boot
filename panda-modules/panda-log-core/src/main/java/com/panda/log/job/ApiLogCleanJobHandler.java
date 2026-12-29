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
        name = "apiLogCleanHandler",
        description = "按 retainDays 参数清理过期接口访问日志"
)
public class ApiLogCleanJobHandler implements SystemJobHandler {

    private final SystemLogMaintenanceApi systemLogMaintenanceApi;

    @Override
    public void execute(long jobId, Map<String, Object> params) {
        int retainDays = LogRetentionDays.resolve(params, 30);
        int count = systemLogMaintenanceApi.cleanExpiredApiLogs(retainDays);
        log.info("接口日志清理任务执行完成，jobId={}, retainDays={}, count={}", jobId, retainDays, count);
    }
}
