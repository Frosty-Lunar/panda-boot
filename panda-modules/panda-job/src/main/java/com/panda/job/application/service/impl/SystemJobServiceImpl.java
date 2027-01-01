package com.panda.job.application.service.impl;

import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.panda.common.entity.PageResult;
import com.panda.common.util.ThrowUtil;
import com.panda.job.application.assembler.SystemJobAssembler;
import com.panda.job.application.dto.AddSystemJobDTO;
import com.panda.job.application.dto.QuerySystemJobDTO;
import com.panda.job.application.dto.UpdateSystemJobDTO;
import com.panda.job.application.scheduling.SystemJobScheduler;
import com.panda.job.application.service.SystemJobService;
import com.panda.job.application.vo.CronPreviewVO;
import com.panda.job.application.vo.SystemJobVO;
import com.panda.job.domain.entity.SystemJob;
import com.panda.job.domain.entity.SystemJobLog;
import com.panda.job.domain.repository.SystemJobLogRepository;
import com.panda.job.domain.repository.SystemJobRepository;
import com.panda.job.framework.CronSupport;
import com.panda.job.framework.SystemJobHandler;
import com.panda.job.framework.SystemJobHandlerRegistry;
import com.panda.job.framework.SystemJobHandlerVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class SystemJobServiceImpl implements SystemJobService {

    private static final int ENABLED_JOB_SYNC_BATCH_SIZE = 100;

    private static final int CRON_PREVIEW_COUNT = 5;

    private final SystemJobRepository systemJobRepository;
    private final SystemJobLogRepository systemJobLogRepository;
    private final SystemJobScheduler scheduler;
    private final SystemJobHandlerRegistry handlerRegistry;

    @Override
    public PageResult<SystemJobVO> pageJobs(QuerySystemJobDTO dto) {
        PageResult<SystemJob> page = systemJobRepository.page(dto);
        List<SystemJobVO> records = SystemJobAssembler.INSTANCE.toVOList(page.getRecords());
        for (int index = 0; index < records.size(); index++) {
            enrichHandlerMetadata(records.get(index), page.getRecords().get(index));
        }
        return new PageResult<>(records, page.getTotal());
    }

    @Override
    public SystemJobVO getJob(Long id) {
        return toVO(getRequiredJob(id));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean createJob(AddSystemJobDTO dto) {
        String jobParams = StrUtil.trimToNull(dto.getJobParams());
        validateJob(dto.getHandlerName(), jobParams, dto.getCronExpression(), dto.getStatus(), dto.getConcurrent(), dto.getMisfirePolicy());
        SystemJob entity = SystemJobAssembler.INSTANCE.toEntity(dto);
        entity.setJobParams(jobParams);
        entity.setMisfirePolicy(defaultMisfirePolicy(dto.getMisfirePolicy()));
        entity.setConcurrent(defaultConcurrent(dto.getConcurrent()));
        boolean saved = systemJobRepository.save(entity);
        if (saved && ObjectUtil.equal(entity.getStatus(), STATUS_ENABLED)) {
            afterCommit(() -> scheduleJob(entity));
        }
        return saved;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean updateJob(Long id, UpdateSystemJobDTO dto) {
        getRequiredJob(id);
        String jobParams = StrUtil.trimToNull(dto.getJobParams());
        validateJob(dto.getHandlerName(), jobParams, dto.getCronExpression(), dto.getStatus(), dto.getConcurrent(), dto.getMisfirePolicy());
        SystemJob entity = SystemJobAssembler.INSTANCE.toEntity(dto);
        entity.setId(id);
        entity.setJobParams(jobParams);
        entity.setMisfirePolicy(defaultMisfirePolicy(dto.getMisfirePolicy()));
        entity.setConcurrent(defaultConcurrent(dto.getConcurrent()));
        boolean updated = systemJobRepository.update(entity);
        if (updated) {
            afterCommit(() -> {
                if (ObjectUtil.equal(entity.getStatus(), STATUS_ENABLED)) {
                    scheduleJob(entity);
                } else {
                    unscheduleJob(id);
                }
            });
        }
        return updated;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean deleteJob(Long id) {
        getRequiredJob(id);
        boolean removed = systemJobRepository.removeById(id);
        if (removed) {
            afterCommit(() -> unscheduleJob(id));
        }
        return removed;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean pauseJob(Long id) {
        getRequiredJob(id);
        SystemJob entity = new SystemJob();
        entity.setId(id);
        entity.setStatus(STATUS_DISABLED);
        boolean updated = systemJobRepository.update(entity);
        if (updated) {
            afterCommit(() -> unscheduleJob(id));
        }
        return updated;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean resumeJob(Long id) {
        SystemJob job = getRequiredJob(id);
        SystemJob entity = new SystemJob();
        entity.setId(id);
        entity.setStatus(STATUS_ENABLED);
        boolean updated = systemJobRepository.update(entity);
        if (updated) {
            job.setStatus(STATUS_ENABLED);
            afterCommit(() -> scheduleJob(job));
        }
        return updated;
    }

    @Override
    public Boolean runJob(Long id) {
        getRequiredJob(id);
        try {
            if (!scheduler.runNow(id)) {
                ThrowUtil.throwException("调度引擎未启用，无法立即执行任务");
            }
        } catch (Exception e) {
            log.error("手动执行定时任务失败，jobId={}", id, e);
            ThrowUtil.throwException("手动执行定时任务失败");
            return false;
        }
        return true;
    }

    @Override
    public void executeJob(Long id) {
        executeJob(getRequiredJob(id), TRIGGER_TYPE_MANUAL);
    }

    @Override
    public void executeScheduledJob(Long id) {
        SystemJob job = systemJobRepository.findById(id);
        if (job == null || !ObjectUtil.equal(job.getStatus(), STATUS_ENABLED)) {
            return;
        }
        executeJob(job, TRIGGER_TYPE_SCHEDULED);
    }

    private void executeJob(SystemJob job, int triggerType) {
        SystemJobHandler handler = handlerRegistry.getRequired(job.getHandlerName());
        LocalDateTime startTime = LocalDateTime.now();
        SystemJobLog logEntity = SystemJobLog.builder()
                .jobId(job.getId())
                .jobName(job.getJobName())
                .jobGroup(job.getJobGroup())
                .handlerName(job.getHandlerName())
                .jobParams(job.getJobParams())
                .startTime(startTime)
                .triggerType(triggerType)
                .build();
        try {
            handler.execute(job.getId(), parseJobParams(job.getJobParams()));
            LocalDateTime endTime = LocalDateTime.now();
            logEntity.setStatus(0);
            logEntity.setEndTime(endTime);
            logEntity.setDurationMs(Duration.between(startTime, endTime).toMillis());
            updateLastRunTime(job.getId(), startTime);
            refreshNextRunTime(job);
        } catch (Exception e) {
            LocalDateTime endTime = LocalDateTime.now();
            logEntity.setStatus(1);
            logEntity.setEndTime(endTime);
            logEntity.setDurationMs(Duration.between(startTime, endTime).toMillis());
            logEntity.setErrorMessage("任务执行失败");
            throw e;
        } finally {
            systemJobLogRepository.save(logEntity);
        }
    }

    @Override
    public void syncEnabledJobs() {
        long lastJobId = 0L;
        while (true) {
            List<SystemJob> jobs = systemJobRepository.listByStatusAfterId(
                    STATUS_ENABLED, lastJobId, ENABLED_JOB_SYNC_BATCH_SIZE);
            if (jobs.isEmpty()) {
                return;
            }
            jobs.forEach(this::scheduleJob);
            lastJobId = jobs.getLast().getId();
        }
    }

    @Override
    public List<SystemJobHandlerVO> listHandlers() {
        return handlerRegistry.listHandlers();
    }

    private void afterCommit(Runnable action) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            action.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                try {
                    action.run();
                } catch (RuntimeException e) {
                    log.error("事务提交后同步定时任务调度失败，将在应用启动时重试", e);
                }
            }
        });
    }

    private SystemJob getRequiredJob(Long id) {
        SystemJob job = systemJobRepository.findById(id);
        ThrowUtil.requireNonNull(job, "定时任务不存在！");
        return job;
    }

    private SystemJobVO toVO(SystemJob job) {
        SystemJobVO vo = SystemJobAssembler.INSTANCE.toVO(job);
        enrichHandlerMetadata(vo, job);
        return vo;
    }

    private void enrichHandlerMetadata(SystemJobVO vo, SystemJob job) {
        if (handlerRegistry.contains(job.getHandlerName())) {
            SystemJobHandlerVO handler = handlerRegistry.getRequiredInfo(job.getHandlerName());
            vo.setHandlerGroup(handler.getHandlerGroup());
            vo.setHandlerClassName(handler.getHandlerClassName());
            vo.setHandlerDescription(handler.getHandlerDescription());
        }
    }

    private void validateJob(String handlerName, String jobParams, String cronExpression, Integer status, Integer concurrent, Integer misfirePolicy) {
        ThrowUtil.throwIf(!handlerRegistry.contains(handlerName), "任务处理器不存在！");
        parseJobParams(jobParams);
        ThrowUtil.throwIf(!CronSupport.isValid(cronExpression), "Cron 表达式非法！");
        ThrowUtil.throwIf(!List.of(STATUS_ENABLED, STATUS_DISABLED).contains(status), "任务状态非法！");
        ThrowUtil.throwIf(!List.of(CONCURRENT_DISABLED, CONCURRENT_ENABLED).contains(defaultConcurrent(concurrent)), "并发配置非法！");
        ThrowUtil.throwIf(!List.of(MISFIRE_FIRE_AND_PROCEED, MISFIRE_IGNORE_MISFIRES, MISFIRE_DO_NOTHING).contains(defaultMisfirePolicy(misfirePolicy)), "错过执行策略非法！");
    }

    @Override
    public CronPreviewVO previewCron(String cronExpression) {
        if (!CronSupport.isValid(cronExpression)) {
            return new CronPreviewVO(false, List.of());
        }
        List<LocalDateTime> nextFireTimes = CronSupport.preview(cronExpression, Instant.now(), CRON_PREVIEW_COUNT).stream()
                .map(instant -> LocalDateTime.ofInstant(instant, ZoneId.systemDefault()))
                .toList();
        return new CronPreviewVO(true, nextFireTimes);
    }

    private Map<String, Object> parseJobParams(String jobParams) {
        if (StrUtil.isBlank(jobParams)) {
            return Map.of();
        }
        try {
            return JSONUtil.parseObj(jobParams);
        } catch (Exception e) {
            ThrowUtil.throwException("任务参数必须是合法 JSON Map！");
            return Map.of();
        }
    }

    private Integer defaultConcurrent(Integer concurrent) {
        return concurrent == null ? CONCURRENT_DISABLED : concurrent;
    }

    private Integer defaultMisfirePolicy(Integer misfirePolicy) {
        return misfirePolicy == null ? MISFIRE_DO_NOTHING : misfirePolicy;
    }

    private void scheduleJob(SystemJob job) {
        Optional<Instant> next = CronSupport.nextFireTime(job.getCronExpression(), Instant.now());
        if (next.isEmpty()) {
            unscheduleJob(job.getId());
            return;
        }
        scheduler.schedule(job.getId(), next.get());
        updateNextRunTime(job.getId(), next.get());
    }

    private void unscheduleJob(Long jobId) {
        scheduler.unschedule(jobId);
    }

    private void refreshNextRunTime(SystemJob job) {
        CronSupport.nextFireTime(job.getCronExpression(), Instant.now())
                .ifPresent(next -> updateNextRunTime(job.getId(), next));
    }

    private void updateNextRunTime(Long id, Instant nextRunTime) {
        SystemJob entity = new SystemJob();
        entity.setId(id);
        entity.setNextRunTime(LocalDateTime.ofInstant(nextRunTime, ZoneId.systemDefault()));
        systemJobRepository.update(entity);
    }

    private void updateLastRunTime(Long id, LocalDateTime lastRunTime) {
        SystemJob entity = new SystemJob();
        entity.setId(id);
        entity.setLastRunTime(lastRunTime);
        systemJobRepository.update(entity);
    }
}
