package com.panda.job.infrastructure.persistence.repository;

import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.StrUtil;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import com.panda.common.entity.PageResult;
import com.panda.framework.query.AdvancedQueryBuilder;
import com.panda.framework.query.AdvancedQueryBuilder.FieldSpec;
import com.panda.framework.query.AdvancedQueryBuilder.FieldType;
import com.panda.framework.repository.AbstractRepositoryImpl;
import com.panda.job.application.assembler.SystemJobLogAssembler;
import com.panda.job.application.dto.QuerySystemJobLogDTO;
import com.panda.job.domain.entity.SystemJobLog;
import com.panda.job.domain.repository.SystemJobLogRepository;
import com.panda.job.infrastructure.persistence.dataobject.SystemJobLogDO;
import com.panda.job.infrastructure.persistence.mapper.SystemJobLogMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static com.panda.job.infrastructure.persistence.dataobject.table.SystemJobLogDOTableDef.SYSTEM_JOB_LOG_DO;

/**
 * 定时任务执行日志仓储实现。
 */
@Repository
public class SystemJobLogRepositoryImpl
        extends AbstractRepositoryImpl<SystemJobLog, SystemJobLogDO, SystemJobLogMapper>
        implements SystemJobLogRepository {

    /** 任务日志允许高级查询的字段白名单 */
    private static final Map<String, FieldSpec> JOB_LOG_ADVANCED_FIELDS = Map.of(
            "jobId", new FieldSpec(SYSTEM_JOB_LOG_DO.JOB_ID, FieldType.NUMBER),
            "jobName", new FieldSpec(SYSTEM_JOB_LOG_DO.JOB_NAME, FieldType.TEXT),
            "jobGroup", new FieldSpec(SYSTEM_JOB_LOG_DO.JOB_GROUP, FieldType.TEXT),
            "handlerName", new FieldSpec(SYSTEM_JOB_LOG_DO.HANDLER_NAME, FieldType.TEXT),
            "status", new FieldSpec(SYSTEM_JOB_LOG_DO.STATUS, FieldType.NUMBER),
            "triggerType", new FieldSpec(SYSTEM_JOB_LOG_DO.TRIGGER_TYPE, FieldType.NUMBER),
            "startTime", new FieldSpec(SYSTEM_JOB_LOG_DO.START_TIME, FieldType.DATETIME),
            "endTime", new FieldSpec(SYSTEM_JOB_LOG_DO.END_TIME, FieldType.DATETIME),
            "durationMs", new FieldSpec(SYSTEM_JOB_LOG_DO.DURATION_MS, FieldType.NUMBER),
            "errorMessage", new FieldSpec(SYSTEM_JOB_LOG_DO.ERROR_MESSAGE, FieldType.TEXT)
    );

    public SystemJobLogRepositoryImpl(SystemJobLogMapper mapper) {
        super(mapper);
    }

    @Override
    protected SystemJobLogDO toDO(SystemJobLog entity) {
        return SystemJobLogAssembler.INSTANCE.toDO(entity);
    }

    @Override
    protected SystemJobLog toEntity(SystemJobLogDO dataObject) {
        return SystemJobLogAssembler.INSTANCE.toEntity(dataObject);
    }

    @Override
    public PageResult<SystemJobLog> page(QuerySystemJobLogDTO dto) {
        QueryWrapper queryWrapper = QueryWrapper.create()
                .where(SYSTEM_JOB_LOG_DO.JOB_ID.eq(dto.getJobId()).when(ObjectUtil.isNotNull(dto.getJobId())))
                .and(SYSTEM_JOB_LOG_DO.JOB_NAME.like(dto.getJobName()).when(StrUtil.isNotBlank(dto.getJobName())))
                .and(SYSTEM_JOB_LOG_DO.HANDLER_NAME.eq(dto.getHandlerName()).when(StrUtil.isNotBlank(dto.getHandlerName())))
                .and(SYSTEM_JOB_LOG_DO.TRIGGER_TYPE.eq(dto.getTriggerType()).when(ObjectUtil.isNotNull(dto.getTriggerType())))
                .and(SYSTEM_JOB_LOG_DO.STATUS.eq(dto.getStatus()).when(ObjectUtil.isNotNull(dto.getStatus())))
                .and(SYSTEM_JOB_LOG_DO.START_TIME.ge(dto.getStartTimeBegin()).when(ObjectUtil.isNotNull(dto.getStartTimeBegin())))
                .and(SYSTEM_JOB_LOG_DO.START_TIME.le(dto.getStartTimeEnd()).when(ObjectUtil.isNotNull(dto.getStartTimeEnd())))
                .orderBy(SYSTEM_JOB_LOG_DO.START_TIME, false);
        AdvancedQueryBuilder.apply(queryWrapper, dto.getAdvancedQuery(), JOB_LOG_ADVANCED_FIELDS);
        Page<SystemJobLogDO> page = mapper.paginate(new Page<>(dto.getPageNo(), dto.getPageSize()), queryWrapper);
        List<SystemJobLog> records = page.getRecords().stream().map(this::toEntity).toList();
        return new PageResult<>(records, page.getTotalRow());
    }

    @Override
    public boolean removeByJobId(Long jobId) {
        return mapper.deleteByQuery(QueryWrapper.create()
                .where(SYSTEM_JOB_LOG_DO.JOB_ID.eq(Objects.requireNonNull(jobId, "jobId")))) > 0;
    }

    @Override
    public int deleteExpiredBefore(LocalDateTime cutoffTime) {
        return mapper.deleteExpiredBefore(cutoffTime);
    }
}
