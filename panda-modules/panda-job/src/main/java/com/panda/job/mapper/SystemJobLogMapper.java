package com.panda.job.mapper;

import com.panda.job.domain.entity.SystemJobLog;
import com.mybatisflex.core.BaseMapper;
import com.mybatisflex.core.query.QueryWrapper;
import org.apache.ibatis.annotations.Mapper;

import java.time.LocalDateTime;

import static com.panda.job.domain.entity.table.SystemJobLogTableDef.SYSTEM_JOB_LOG;

@Mapper
public interface SystemJobLogMapper extends BaseMapper<SystemJobLog> {

    /**
     * 删除指定截止时间之前的执行日志（按开始时间判定）。
     *
     * @return 实际删除行数
     */
    default int deleteExpiredBefore(LocalDateTime cutoffTime) {
        return deleteByQuery(QueryWrapper.create().where(SYSTEM_JOB_LOG.START_TIME.lt(cutoffTime)));
    }
}
