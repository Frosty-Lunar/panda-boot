package com.panda.job.application.scheduling;

import com.panda.job.framework.SystemJobHandler;
import com.panda.job.framework.SystemJobHandlerDefinition;
import com.panda.job.framework.LogRetentionDays;
import com.panda.job.application.service.SystemJobLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
@SystemJobHandlerDefinition(
        group = "日志清理",
        name = "jobLogCleanHandler",
        description = "按 retainDays 参数清理过期定时任务执行日志"
)
public class JobLogCleanJobHandler implements SystemJobHandler {

    private final SystemJobLogService systemJobLogService;

    @Override
    public void execute(long jobId, Map<String, Object> params) {
        int retainDays = LogRetentionDays.resolve(params, 90);
        int count = systemJobLogService.cleanExpiredLogs(retainDays);
        log.info("定时任务日志清理任务执行完成，jobId={}, retainDays={}, count={}", jobId, retainDays, count);
    }
}
