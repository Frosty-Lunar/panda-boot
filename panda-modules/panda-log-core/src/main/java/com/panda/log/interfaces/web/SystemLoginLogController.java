package com.panda.log.interfaces.web;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.idev.excel.EasyExcel;
import com.panda.api.log.ApiLog;
import com.panda.api.log.LoginLogVO;
import com.panda.common.entity.BatchIdsRequest;
import com.panda.common.entity.PageResult;
import com.panda.common.result.CommonResult;
import com.panda.log.application.monitor.SystemLoginLogService;
import com.panda.log.application.monitor.dto.loginlog.LoginLogExportDTO;
import com.panda.log.application.monitor.dto.loginlog.LoginLogQueryDTO;
import com.panda.log.application.monitor.vo.loginlog.LoginLogExportVO;
import com.panda.security.auth.StpSystem;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import static com.panda.common.constant.PermissionConstants.MONITOR_LOGIN_LOG_BATCH_DELETE;
import static com.panda.common.constant.PermissionConstants.MONITOR_LOGIN_LOG_DELETE;
import static com.panda.common.constant.PermissionConstants.MONITOR_LOGIN_LOG_EXPORT;
import static com.panda.common.constant.PermissionConstants.MONITOR_LOGIN_LOG_GET;
import static com.panda.common.constant.PermissionConstants.MONITOR_LOGIN_LOG_PAGE;

/**
 * 系统登录日志管理
 */
@Slf4j
@RestController
@Validated
@Tag(name = "系统登录日志管理")
@RequiredArgsConstructor
@RequestMapping("/system/monitor/login-log")
public class SystemLoginLogController {

    private final SystemLoginLogService systemLoginLogService;

    @GetMapping("/page")
    @Operation(operationId = "1", summary = "分页查询登录日志")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = MONITOR_LOGIN_LOG_PAGE)
    @ApiLog(value = "分页查询登录日志", recordResponseBody = false)
    public CommonResult<PageResult<LoginLogVO>> pageQuery(
            @Parameter(description = "查询参数") @Validated LoginLogQueryDTO queryDTO) {
        PageResult<LoginLogVO> result = systemLoginLogService.pageQuery(queryDTO);
        return CommonResult.data(result);
    }

    @GetMapping("/export")
    @Operation(operationId = "2", summary = "导出登录日志")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = MONITOR_LOGIN_LOG_EXPORT)
    @ApiLog(value = "导出登录日志", recordResponseBody = false)
    public void exportLoginLogs(
            @Parameter(description = "导出参数") @Validated LoginLogExportDTO exportDTO,
            HttpServletResponse response) throws IOException {

        List<LoginLogExportVO> exportVOList = systemLoginLogService.exportLoginLogs(exportDTO);

        String fileName = "登录日志_" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setCharacterEncoding("utf-8");
        String encodedFileName = URLEncoder.encode(fileName, StandardCharsets.UTF_8).replaceAll("\\+", "%20");
        response.setHeader("Content-disposition", "attachment;filename*=utf-8''" + encodedFileName + ".xlsx");

        EasyExcel.write(response.getOutputStream(), LoginLogExportVO.class)
                .sheet("登录日志")
                .doWrite(exportVOList);
    }

    @GetMapping("/{id}")
    @Operation(operationId = "3", summary = "获取登录日志详情")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = MONITOR_LOGIN_LOG_GET)
    @ApiLog("获取登录日志详情")
    public CommonResult<LoginLogVO> getLoginLogById(
            @Parameter(description = "登录日志ID") @PathVariable @Positive Long id) {

        LoginLogVO loginLogVO = systemLoginLogService.getLoginLogById(id);
        if (loginLogVO == null) {
            return CommonResult.failure("登录日志不存在");
        }
        return CommonResult.data(loginLogVO);
    }

    @DeleteMapping("/{id}")
    @Operation(operationId = "5", summary = "删除登录日志")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = MONITOR_LOGIN_LOG_DELETE)
    @ApiLog("删除登录日志")
    public CommonResult<Boolean> deleteLoginLog(
            @Parameter(description = "登录日志ID") @PathVariable @Positive Long id) {

        boolean result = systemLoginLogService.deleteLoginLog(id);
        return CommonResult.status(result);
    }

    @DeleteMapping("/batch")
    @Operation(operationId = "6", summary = "批量删除登录日志")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = MONITOR_LOGIN_LOG_BATCH_DELETE)
    @ApiLog("批量删除登录日志")
    public CommonResult<Boolean> batchDeleteLoginLogs(
            @Parameter(description = "登录日志ID列表") @Validated @RequestBody BatchIdsRequest request) {

        boolean result = systemLoginLogService.deleteLoginLogs(request.ids());
        return CommonResult.status(result);
    }
}
