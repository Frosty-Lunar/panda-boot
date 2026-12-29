package com.panda.system.interfaces.web.monitor;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.panda.api.log.ApiLog;
import com.panda.common.constant.PermissionConstants;
import com.panda.common.result.CommonResult;
import com.panda.system.domain.vo.monitor.SystemMonitorSummaryVO;
import com.panda.security.auth.StpSystem;
import com.panda.system.application.service.monitor.SystemMonitorService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 系统监控控制器
 */
@Tag(name = "系统监控", description = "系统运行环境监控相关接口")
@RestController
@RequestMapping("/system/monitor/system")
@RequiredArgsConstructor
public class SystemMonitorController {

    private final SystemMonitorService systemMonitorService;

    @Operation(summary = "获取系统监控摘要")
    @GetMapping("/summary")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = PermissionConstants.MONITOR_SYSTEM_QUERY)
    @ApiLog(value = "获取系统监控摘要", recordResponseBody = false)
    public CommonResult<SystemMonitorSummaryVO> getSystemSummary() {
        return CommonResult.success("获取系统监控摘要成功", systemMonitorService.getSystemSummary());
    }
}
