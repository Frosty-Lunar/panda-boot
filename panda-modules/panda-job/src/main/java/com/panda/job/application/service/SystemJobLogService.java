package com.panda.job.application.service;

import com.panda.common.entity.PageResult;
import com.panda.job.application.dto.QuerySystemJobLogDTO;
import com.panda.job.domain.entity.SystemJobLog;
import com.panda.job.application.vo.SystemJobLogVO;
import com.mybatisflex.core.service.IService;

public interface SystemJobLogService extends IService<SystemJobLog> {

    PageResult<SystemJobLogVO> pageJobLogs(QuerySystemJobLogDTO dto);

    Boolean cleanJobLogs(Long jobId);

    /**
     * 清理指定保留天数之前的执行日志。
     *
     * @return 实际删除行数
     */
    int cleanExpiredLogs(int days);
}