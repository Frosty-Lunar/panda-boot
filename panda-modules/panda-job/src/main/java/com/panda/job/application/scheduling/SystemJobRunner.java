package com.panda.job.application.scheduling;

import com.panda.job.application.service.SystemJobService;
import com.panda.job.domain.entity.SystemJob;
import com.panda.job.domain.repository.SystemJobRepository;
import com.panda.job.framework.CronSupport;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/**
 * {@link ScheduledJobRunner} 的业务实现：调度引擎回调时委托给 {@link SystemJobService} 执行，
 * 并基于数据库中最新 cron 计算下一次执行时间。
 */
@Component
@RequiredArgsConstructor
public class SystemJobRunner implements ScheduledJobRunner {

    private final SystemJobService systemJobService;
    private final SystemJobRepository systemJobRepository;

    @Override
    public void runScheduled(Long jobId) {
        systemJobService.executeScheduledJob(jobId);
    }

    @Override
    public void runManual(Long jobId) {
        systemJobService.executeJob(jobId);
    }

    @Override
    public Optional<Instant> nextExecutionTime(Long jobId) {
        SystemJob job = systemJobRepository.findById(jobId);
        if (job == null || !Objects.equals(job.getStatus(), SystemJobService.STATUS_ENABLED)) {
            return Optional.empty();
        }
        return CronSupport.nextFireTime(job.getCronExpression(), Instant.now());
    }
}
