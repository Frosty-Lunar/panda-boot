package com.panda.job.domain.repository;

import com.panda.common.entity.PageResult;
import com.panda.framework.repository.Repository;
import com.panda.job.application.dto.QuerySystemJobDTO;
import com.panda.job.domain.entity.SystemJob;

import java.util.List;

/**
 * 定时任务仓储契约。
 */
public interface SystemJobRepository extends Repository<SystemJob> {

    PageResult<SystemJob> page(QuerySystemJobDTO query);

    List<SystemJob> listByStatusAfterId(Integer status, long lastJobId, int limit);
}
