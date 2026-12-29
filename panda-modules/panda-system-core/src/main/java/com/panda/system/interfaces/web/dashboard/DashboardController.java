package com.panda.system.interfaces.web.dashboard;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.panda.api.log.ApiLog;
import com.panda.common.result.CommonResult;
import com.panda.system.domain.vo.dashboard.AnalysisDataVO;
import com.panda.system.domain.vo.dashboard.WorkspaceDataVO;
import com.panda.security.auth.StpSystem;
import com.panda.system.application.service.dashboard.DashboardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 仪表盘分析页控制器
 */
@RestController
@Tag(name = "仪表盘分析")
@RequiredArgsConstructor
@RequestMapping("/system/dashboard")
public class DashboardController {

    private final DashboardService dashboardService;

    @GetMapping("/analysis")
    @Operation(summary = "获取分析页数据")
    @SaCheckPermission(value = "dashboard:analysis:query", type = StpSystem.LOGIN_TYPE)
    @ApiLog("获取仪表盘分析数据")
    public CommonResult<AnalysisDataVO> getAnalysisData() {
        return CommonResult.data(dashboardService.getAnalysisData());
    }

    /**
     * 工作台首屏聚合接口：登录动态 + 系统信息一次返回，页面级请求由 2 次降为 1 次。
     * 权限校验统一在接口层完成（登录校验），Service 层不再做权限判断。
     */
    @GetMapping("/workspace")
    @Operation(summary = "获取工作台聚合数据")
    @SaCheckLogin(type = StpSystem.LOGIN_TYPE)
    @ApiLog(value = "获取工作台聚合数据", recordResponseBody = false)
    public CommonResult<WorkspaceDataVO> getWorkspaceData() {
        return CommonResult.data(dashboardService.getWorkspaceData());
    }
}
