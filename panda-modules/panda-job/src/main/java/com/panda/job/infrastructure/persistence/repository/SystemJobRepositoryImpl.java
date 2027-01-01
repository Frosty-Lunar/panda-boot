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
import com.panda.job.application.assembler.SystemJobAssembler;
import com.panda.job.application.dto.QuerySystemJobDTO;
import com.panda.job.domain.entity.SystemJob;
import com.panda.job.domain.repository.SystemJobRepository;
import com.panda.job.infrastructure.persistence.dataobject.SystemJobDO;
import com.panda.job.infrastructure.persistence.mapper.SystemJobMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

import static com.panda.job.infrastructure.persistence.dataobject.table.SystemJobDOTableDef.SYSTEM_JOB_DO;

/**
 * 定时任务仓储实现。
 */
@Repository
public class SystemJobRepositoryImpl
        extends AbstractRepositoryImpl<SystemJob, SystemJobDO, SystemJobMapper>
        implements SystemJobRepository {

    /** 任务列表允许高级查询的字段白名单 */
    private static final Map<String, FieldSpec> JOB_ADVANCED_FIELDS = Map.of(
            "jobName", new FieldSpec(SYSTEM_JOB_DO.JOB_NAME, FieldType.TEXT),
            "jobGroup", new FieldSpec(SYSTEM_JOB_DO.JOB_GROUP, FieldType.TEXT),
            "handlerName", new FieldSpec(SYSTEM_JOB_DO.HANDLER_NAME, FieldType.TEXT),
            "status", new FieldSpec(SYSTEM_JOB_DO.STATUS, FieldType.NUMBER),
            "concurrent", new FieldSpec(SYSTEM_JOB_DO.CONCURRENT, FieldType.NUMBER),
            "createTime", new FieldSpec(SYSTEM_JOB_DO.CREATE_TIME, FieldType.DATETIME),
            "lastRunTime", new FieldSpec(SYSTEM_JOB_DO.LAST_RUN_TIME, FieldType.DATETIME),
            "nextRunTime", new FieldSpec(SYSTEM_JOB_DO.NEXT_RUN_TIME, FieldType.DATETIME)
    );

    public SystemJobRepositoryImpl(SystemJobMapper mapper) {
        super(mapper);
    }

    @Override
    protected SystemJobDO toDO(SystemJob entity) {
        return SystemJobAssembler.INSTANCE.toDO(entity);
    }

    @Override
    protected SystemJob toEntity(SystemJobDO dataObject) {
        return SystemJobAssembler.INSTANCE.toEntity(dataObject);
    }

    @Override
    public PageResult<SystemJob> page(QuerySystemJobDTO dto) {
        QueryWrapper queryWrapper = QueryWrapper.create()
                .where(SYSTEM_JOB_DO.JOB_NAME.like(dto.getJobName()).when(StrUtil.isNotBlank(dto.getJobName())))
                .and(SYSTEM_JOB_DO.JOB_GROUP.eq(dto.getJobGroup()).when(StrUtil.isNotBlank(dto.getJobGroup())))
                .and(SYSTEM_JOB_DO.HANDLER_NAME.eq(dto.getHandlerName()).when(StrUtil.isNotBlank(dto.getHandlerName())))
                .and(SYSTEM_JOB_DO.STATUS.eq(dto.getStatus()).when(ObjectUtil.isNotNull(dto.getStatus())))
                .orderBy(SYSTEM_JOB_DO.CREATE_TIME, false);
        AdvancedQueryBuilder.apply(queryWrapper, dto.getAdvancedQuery(), JOB_ADVANCED_FIELDS);
        Page<SystemJobDO> page = mapper.paginate(new Page<>(dto.getPageNo(), dto.getPageSize()), queryWrapper);
        List<SystemJob> records = page.getRecords().stream().map(this::toEntity).toList();
        return new PageResult<>(records, page.getTotalRow());
    }

    @Override
    public List<SystemJob> listByStatusAfterId(Integer status, long lastJobId, int limit) {
        return mapper.selectListByQuery(QueryWrapper.create()
                        .where(SYSTEM_JOB_DO.STATUS.eq(status))
                        .and(SYSTEM_JOB_DO.ID.gt(lastJobId))
                        .orderBy(SYSTEM_JOB_DO.ID, true)
                        .limit(limit))
                .stream().map(this::toEntity).toList();
    }
}
