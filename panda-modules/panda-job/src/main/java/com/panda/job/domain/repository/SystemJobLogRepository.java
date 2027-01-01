package com.panda.job.domain.repository;

import com.panda.common.entity.PageResult;
import com.panda.framework.repository.Repository;
import com.panda.job.application.dto.QuerySystemJobLogDTO;
import com.panda.job.domain.entity.SystemJobLog;

import java.time.LocalDateTime;

/**
 * 定时任务执行日志仓储契约。
 */
public interface SystemJobLogRepository extends Repository<SystemJobLog> {

    PageResult<SystemJobLog> page(QuerySystemJobLogDTO query);

    boolean removeByJobId(Long jobId);

    int deleteExpiredBefore(LocalDateTime cutoffTime);
}
