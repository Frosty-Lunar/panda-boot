package com.panda.job.application.service.impl;

import com.panda.common.entity.PageResult;
import com.panda.common.exception.BusinessException;
import com.panda.job.application.assembler.SystemJobLogAssembler;
import com.panda.job.application.dto.QuerySystemJobLogDTO;
import com.panda.job.application.service.SystemJobLogService;
import com.panda.job.application.vo.SystemJobLogVO;
import com.panda.job.domain.entity.SystemJobLog;
import com.panda.job.domain.repository.SystemJobLogRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
public class SystemJobLogServiceImpl implements SystemJobLogService {

    private final SystemJobLogRepository systemJobLogRepository;

    @Override
    public PageResult<SystemJobLogVO> pageJobLogs(QuerySystemJobLogDTO dto) {
        PageResult<SystemJobLog> page = systemJobLogRepository.page(dto);
        List<SystemJobLogVO> records = SystemJobLogAssembler.INSTANCE.toVOList(page.getRecords());
        return new PageResult<>(records, page.getTotal());
    }

    @Override
    public Boolean cleanJobLogs(Long jobId) {
        return systemJobLogRepository.removeByJobId(jobId);
    }

    @Override
    public int cleanExpiredLogs(int days) {
        if (days < 1 || days > 3650) {
            throw new BusinessException("定时任务日志保留天数必须在1至3650天之间");
        }
        return systemJobLogRepository.deleteExpiredBefore(LocalDate.now().minusDays(days).atStartOfDay());
    }
}
