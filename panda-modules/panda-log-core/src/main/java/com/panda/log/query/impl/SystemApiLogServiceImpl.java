package com.panda.log.query.impl;

import cn.hutool.core.date.DateUtil;
import com.panda.api.log.ApiLogQuery;
import com.panda.api.log.ApiLogStats;
import com.panda.api.log.LoginLogEnrichment;
import com.panda.common.constant.CommonConstant;
import com.panda.common.constant.DictTypeConstants;
import com.panda.common.entity.PageResult;
import com.panda.common.exception.BusinessException;
import com.panda.log.domain.dto.monitor.apilog.ApiLogExportDTO;
import com.panda.log.domain.dto.monitor.apilog.ApiLogQueryDTO;
import com.panda.log.domain.vo.monitor.apilog.*;
import com.panda.log.store.mysql.MysqlLogStorage;
import com.panda.log.query.SystemApiLogService;
import com.panda.common.util.CollectionUtils;
import com.panda.common.util.ExcelUtils;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

@Slf4j
@Service
@RequiredArgsConstructor
public class SystemApiLogServiceImpl implements SystemApiLogService {
    private final MysqlLogStorage storage;
    private final ObjectProvider<LoginLogEnrichment> enrichmentProvider;


    @Override
    public PageResult<ApiLogVO> getApiLogPage(ApiLogQueryDTO dto) {
        var page = storage.findApiLogs(query(dto));
        return new PageResult<>(page.records().stream().map(LogViewMapping::toApiLogVO).toList(), page.total());
    }

    @Override
    public ApiLogDetailVO getApiLogDetail(Long id) {
        return storage.findApiLog(id).map(LogViewMapping::toApiLogDetailVO)
                .orElseThrow(() -> new BusinessException("接口日志不存在"));
    }

    @Override
    public void exportApiLog(ApiLogExportDTO dto, HttpServletResponse response) {
        // Resolve before the export error wrapper so disabled storage has an explicit business error.
        try {
            AtomicInteger number = new AtomicInteger(1);
            List<ApiLogExportVO> records = storage.exportApiLogs(query(dto), CommonConstant.MAX_EXPORT_ROWS).stream()
                    .map(LogViewMapping::toApiLogExportVO).toList();
            LoginLogEnrichment enrichment = enrichmentProvider.getIfAvailable();
            for (ApiLogExportVO vo : records) {
                vo.setSerialNumber(number.getAndIncrement());
                // The existing Excel converter normalizes numeric success codes to boolean dictionary values.
                String value = "1".equals(vo.getSuccess()) ? "true" : "0".equals(vo.getSuccess()) ? "false" : vo.getSuccess();
                String label = enrichment == null || value == null ? null : enrichment.labelOf(DictTypeConstants.YES_NO, value);
                vo.setSuccess(label == null ? "" : label);
            }
            ExcelUtils.write(response, "api-log-" + DateUtil.today(), "API日志", ApiLogExportVO.class, records);
        } catch (Exception exception) {
            log.error("导出接口日志失败", exception);
            throw new BusinessException("导出接口日志失败");
        }
    }

    @Override
    public boolean deleteApiLog(Long id) { return storage.deleteApiLogs(List.of(id)); }

    @Override
    public boolean deleteApiLogBatch(List<Long> ids) { return storage.deleteApiLogs(CollectionUtils.normalizeBatchIds(ids)); }

    @Override
    public boolean clearApiLog() { return storage.clearApiLogs(); }

    @Override
    public int cleanExpiredLogs(int days) { return cleanExpiredLogs(days, LocalDate.now()); }

    int cleanExpiredLogs(int days, LocalDate today) {
        if (days < 1 || days > 3650) { throw new BusinessException("接口日志保留天数必须在1至3650天之间"); }
        return storage.cleanApiLogs(today.minusDays(days).atStartOfDay());
    }

    @Override
    public ApiLogStatsVO getApiLogStats() { return getApiLogStats(LocalDate.now()); }

    ApiLogStatsVO getApiLogStats(LocalDate today) {
        LocalDateTime start = today.atStartOfDay();
        ApiLogStats stats = storage.apiStats(start, start.plusDays(1));
        return ApiLogStatsVO.builder().totalCount(stats.totalCount()).successCount(stats.successCount())
                .failCount(stats.failCount()).avgDuration(stats.avgDuration()).todayCount(stats.todayCount())
                .todaySuccessRate(stats.todaySuccessRate()).build();
    }

    private ApiLogQuery query(ApiLogQueryDTO dto) {
        return new ApiLogQuery(dto.getPageNo(), dto.getPageSize(), dto.getTraceId(), dto.getUsername(), dto.getApiName(),
                dto.getRequestMethod(), dto.getRequestUrl(), dto.getClientIp(),
                dto.getSuccess() == null ? null : dto.getSuccess() ? 1 : 0,
                dto.getStartTimeBegin(), dto.getStartTimeEnd(), dto.getDurationMin(), dto.getDurationMax(),
                dto.getAdvancedQuery());
    }

    private ApiLogQuery query(ApiLogExportDTO dto) {
        return new ApiLogQuery(1, CommonConstant.MAX_EXPORT_ROWS, dto.getTraceId(), dto.getUsername(), dto.getApiName(),
                dto.getRequestMethod(), dto.getRequestUrl(), dto.getClientIp(),
                dto.getSuccess() == null ? null : dto.getSuccess() ? 1 : 0,
                dto.getStartTimeBegin(), dto.getStartTimeEnd(), dto.getDurationMin(), dto.getDurationMax());
    }
}
