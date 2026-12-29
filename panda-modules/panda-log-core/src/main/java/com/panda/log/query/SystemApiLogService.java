package com.panda.log.query;

import com.panda.common.entity.PageResult;
import com.panda.log.domain.dto.monitor.apilog.ApiLogExportDTO;
import com.panda.log.domain.dto.monitor.apilog.ApiLogQueryDTO;
import com.panda.log.domain.vo.monitor.apilog.ApiLogDetailVO;
import com.panda.log.domain.vo.monitor.apilog.ApiLogStatsVO;
import com.panda.log.domain.vo.monitor.apilog.ApiLogVO;
import jakarta.servlet.http.HttpServletResponse;

import java.util.List;

/** HTTP application facade. Collection uses LogEventPublisher, never an ORM service. */
public interface SystemApiLogService {
    PageResult<ApiLogVO> getApiLogPage(ApiLogQueryDTO queryDTO);
    ApiLogDetailVO getApiLogDetail(Long id);
    boolean deleteApiLog(Long id);
    boolean deleteApiLogBatch(List<Long> ids);
    boolean clearApiLog();
    void exportApiLog(ApiLogExportDTO exportDTO, HttpServletResponse response);
    int cleanExpiredLogs(int days);
    ApiLogStatsVO getApiLogStats();
}
