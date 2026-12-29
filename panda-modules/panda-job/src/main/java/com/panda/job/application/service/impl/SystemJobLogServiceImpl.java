package com.panda.job.application.service.impl;

import cn.hutool.core.util.StrUtil;
import cn.hutool.core.util.ObjectUtil;
import com.panda.common.entity.PageResult;
import com.panda.common.exception.BusinessException;
import com.panda.job.application.dto.QuerySystemJobLogDTO;
import com.panda.job.domain.entity.SystemJobLog;
import com.panda.job.application.vo.SystemJobLogVO;
import com.panda.job.mapper.SystemJobLogMapper;
import com.panda.job.application.service.SystemJobLogService;
import com.panda.job.application.convert.SystemJobLogConvert;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

import static com.panda.job.domain.entity.table.SystemJobLogTableDef.SYSTEM_JOB_LOG;

@Service
@RequiredArgsConstructor
public class SystemJobLogServiceImpl extends ServiceImpl<SystemJobLogMapper, SystemJobLog> implements SystemJobLogService {


    @Override
    public PageResult<SystemJobLogVO> pageJobLogs(QuerySystemJobLogDTO dto) {
        QueryWrapper queryWrapper = QueryWrapper.create()
                .where(SYSTEM_JOB_LOG.JOB_ID.eq(dto.getJobId()).when(ObjectUtil.isNotNull(dto.getJobId())))
                .and(SYSTEM_JOB_LOG.JOB_NAME.like(dto.getJobName()).when(StrUtil.isNotBlank(dto.getJobName())))
                .and(SYSTEM_JOB_LOG.HANDLER_NAME.eq(dto.getHandlerName()).when(StrUtil.isNotBlank(dto.getHandlerName())))
                .and(SYSTEM_JOB_LOG.TRIGGER_TYPE.eq(dto.getTriggerType()).when(ObjectUtil.isNotNull(dto.getTriggerType())))
                .and(SYSTEM_JOB_LOG.STATUS.eq(dto.getStatus()).when(ObjectUtil.isNotNull(dto.getStatus())))
                .and(SYSTEM_JOB_LOG.START_TIME.ge(dto.getStartTimeBegin()).when(ObjectUtil.isNotNull(dto.getStartTimeBegin())))
                .and(SYSTEM_JOB_LOG.START_TIME.le(dto.getStartTimeEnd()).when(ObjectUtil.isNotNull(dto.getStartTimeEnd())))
                .orderBy(SYSTEM_JOB_LOG.START_TIME, false);
        Page<SystemJobLog> page = page(new Page<>(dto.getPageNo(), dto.getPageSize()), queryWrapper);
        List<SystemJobLogVO> records = SystemJobLogConvert.INSTANCE.toVOList(page.getRecords());
        return new PageResult<>(records, page.getTotalRow());
    }

    @Override
    public Boolean cleanJobLogs(Long jobId) {
        return remove(QueryWrapper.create().where(SYSTEM_JOB_LOG.JOB_ID.eq(Objects.requireNonNull(jobId, "jobId"))));
    }

    @Override
    public int cleanExpiredLogs(int days) {
        if (days < 1 || days > 3650) {
            throw new BusinessException("定时任务日志保留天数必须在1至3650天之间");
        }
        return getMapper().deleteExpiredBefore(LocalDate.now().minusDays(days).atStartOfDay());
    }
}
