package com.panda.job.infrastructure.persistence.mapper;

import com.mybatisflex.core.BaseMapper;
import com.mybatisflex.core.query.QueryWrapper;
import com.panda.job.infrastructure.persistence.dataobject.SystemJobLogDO;
import org.apache.ibatis.annotations.Mapper;

import java.time.LocalDateTime;

import static com.panda.job.infrastructure.persistence.dataobject.table.SystemJobLogDOTableDef.SYSTEM_JOB_LOG_DO;

@Mapper
public interface SystemJobLogMapper extends BaseMapper<SystemJobLogDO> {

    /**
     * 删除指定截止时间之前的执行日志（按开始时间判定）。
     *
     * @return 实际删除行数
     */
    default int deleteExpiredBefore(LocalDateTime cutoffTime) {
        return deleteByQuery(QueryWrapper.create().where(SYSTEM_JOB_LOG_DO.START_TIME.lt(cutoffTime)));
    }
}
