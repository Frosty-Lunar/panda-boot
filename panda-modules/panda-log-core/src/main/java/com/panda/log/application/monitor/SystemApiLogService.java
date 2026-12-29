package com.panda.log.application.monitor;

import com.panda.common.entity.PageResult;
import com.panda.log.application.monitor.dto.apilog.ApiLogExportDTO;
import com.panda.log.application.monitor.dto.apilog.ApiLogQueryDTO;
import com.panda.log.application.monitor.vo.apilog.ApiLogDetailVO;
import com.panda.log.application.monitor.vo.apilog.ApiLogExportVO;
import com.panda.log.application.monitor.vo.apilog.ApiLogStatsVO;
import com.panda.log.application.monitor.vo.apilog.ApiLogVO;
import java.util.List;

/** API log application facade. Collection uses LogEventPublisher, never an ORM service. */
public interface SystemApiLogService {
    PageResult<ApiLogVO> getApiLogPage(ApiLogQueryDTO queryDTO);
    ApiLogDetailVO getApiLogDetail(Long id);
    boolean deleteApiLog(Long id);
    boolean deleteApiLogBatch(List<Long> ids);
    boolean clearApiLog();
    List<ApiLogExportVO> exportApiLog(ApiLogExportDTO exportDTO);
    int cleanExpiredLogs(int days);
    ApiLogStatsVO getApiLogStats();
}
