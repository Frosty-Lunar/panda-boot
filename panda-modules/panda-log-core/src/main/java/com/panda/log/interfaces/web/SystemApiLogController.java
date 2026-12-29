package com.panda.log.interfaces.web;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.hutool.core.date.DateUtil;
import com.panda.api.log.ApiLog;
import com.panda.common.constant.PermissionConstants;
import com.panda.common.entity.BatchIdsRequest;
import com.panda.common.entity.PageResult;
import com.panda.common.exception.BusinessException;
import com.panda.common.result.CommonResult;
import com.panda.common.util.ExcelUtils;
import com.panda.log.application.monitor.SystemApiLogService;
import com.panda.log.application.monitor.dto.apilog.ApiLogExportDTO;
import com.panda.log.application.monitor.dto.apilog.ApiLogQueryDTO;
import com.panda.log.application.monitor.vo.apilog.ApiLogDetailVO;
import com.panda.log.application.monitor.vo.apilog.ApiLogExportVO;
import com.panda.log.application.monitor.vo.apilog.ApiLogStatsVO;
import com.panda.log.application.monitor.vo.apilog.ApiLogVO;
import com.panda.security.auth.StpSystem;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import java.util.List;

/**
 * 系统接口日志管理
 *
 * @author panda
 */
@Slf4j
@RestController
@Validated
@Tag(name = "系统接口日志管理")
@RequiredArgsConstructor
@RequestMapping("/system/monitor/api-log")
public class SystemApiLogController {

    private final SystemApiLogService systemApiLogService;

    @GetMapping("/page")
    @Operation(operationId = "1", summary = "分页查询接口日志")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = PermissionConstants.MONITOR_API_LOG_PAGE)
    @ApiLog(value = "分页查询接口日志", recordResponseBody = false)
    public CommonResult<PageResult<ApiLogVO>> getApiLogPage(@Parameter(description = "查询条件") @Validated ApiLogQueryDTO queryDTO) {
        PageResult<ApiLogVO> result = systemApiLogService.getApiLogPage(queryDTO);
        return CommonResult.data(result);
    }

    @GetMapping("/detail/{id}")
    @Operation(operationId = "2", summary = "获取接口日志详情")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = PermissionConstants.MONITOR_API_LOG_DETAIL)
    @ApiLog(value = "获取接口日志详情", recordResponseBody = false)
    public CommonResult<ApiLogDetailVO> getApiLogDetail(@Parameter(description = "日志ID") @PathVariable @Positive Long id) {
        ApiLogDetailVO result = systemApiLogService.getApiLogDetail(id);
        return CommonResult.data(result);
    }

    @DeleteMapping("/delete/{id}")
    @Operation(operationId = "3", summary = "删除接口日志")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = PermissionConstants.MONITOR_API_LOG_DELETE)
    @ApiLog("删除接口日志")
    public CommonResult<Boolean> deleteApiLog(@Parameter(description = "日志ID") @PathVariable @Positive Long id) {
        boolean result = systemApiLogService.deleteApiLog(id);
        return CommonResult.status(result);
    }

    @DeleteMapping("/deleteBatch")
    @Operation(operationId = "4", summary = "批量删除接口日志")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = PermissionConstants.MONITOR_API_LOG_BATCH_DELETE)
    @ApiLog("批量删除接口日志")
    public CommonResult<Boolean> deleteApiLogBatch(@Parameter(description = "日志ID列表") @Validated @RequestBody BatchIdsRequest request) {
        boolean result = systemApiLogService.deleteApiLogBatch(request.ids());
        return CommonResult.status(result);
    }

    @DeleteMapping("/clear")
    @Operation(operationId = "5", summary = "清空接口日志")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = PermissionConstants.MONITOR_API_LOG_CLEAR)
    @ApiLog("清空接口日志")
    public CommonResult<Boolean> clearApiLog() {
        boolean result = systemApiLogService.clearApiLog();
        return CommonResult.status(result);
    }

    @GetMapping("/export")
    @Operation(operationId = "6", summary = "导出接口日志")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = PermissionConstants.MONITOR_API_LOG_EXPORT)
    @ApiLog(value = "导出接口日志", recordResponseBody = false)
    public void exportApiLog(@Parameter(description = "导出条件") @Validated ApiLogExportDTO exportDTO,
                           HttpServletResponse response) {
        try {
            List<ApiLogExportVO> records = systemApiLogService.exportApiLog(exportDTO);
            ExcelUtils.write(response, "api-log-" + DateUtil.today(), "API日志", ApiLogExportVO.class, records);
        } catch (Exception exception) {
            log.error("导出接口日志失败", exception);
            throw new BusinessException("导出接口日志失败");
        }
    }

    @PostMapping("/cleanExpired")
    @Operation(operationId = "7", summary = "清理过期日志")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = PermissionConstants.MONITOR_API_LOG_CLEAN_EXPIRED)
    @ApiLog("清理过期日志")
    public CommonResult<Integer> cleanExpiredLogs(@Parameter(description = "保留天数") @RequestParam(defaultValue = "30") @Min(value = 1, message = "保留天数必须大于0") @Max(value = 3650, message = "保留天数不能超过3650天") int days) {
        int count = systemApiLogService.cleanExpiredLogs(days);
        return CommonResult.data(count);
    }

    @GetMapping("/stats")
    @Operation(operationId = "8", summary = "获取API日志统计信息")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = PermissionConstants.MONITOR_API_LOG_STATS)
    @ApiLog(value = "获取API日志统计信息", recordResponseBody = false)
    public CommonResult<ApiLogStatsVO> getApiLogStats() {
        ApiLogStatsVO stats = systemApiLogService.getApiLogStats();
        return CommonResult.data(stats);
    }
}
