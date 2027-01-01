package com.panda.job.application.service;

import com.panda.common.entity.PageResult;
import com.panda.job.application.dto.QuerySystemJobLogDTO;
import com.panda.job.application.vo.SystemJobLogVO;

public interface SystemJobLogService {

    PageResult<SystemJobLogVO> pageJobLogs(QuerySystemJobLogDTO dto);

    Boolean cleanJobLogs(Long jobId);

    /**
     * 清理指定保留天数之前的执行日志。
     *
     * @return 实际删除行数
     */
    int cleanExpiredLogs(int days);
}
