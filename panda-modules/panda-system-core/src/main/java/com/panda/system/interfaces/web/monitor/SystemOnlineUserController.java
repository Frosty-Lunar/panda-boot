package com.panda.system.interfaces.web.monitor;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.panda.api.log.ApiLog;
import com.panda.common.entity.PageResult;
import com.panda.common.result.CommonResult;
import com.panda.system.domain.dto.monitor.onlineuser.OnlineUserQueryDTO;
import com.panda.system.domain.dto.monitor.onlineuser.RevokeAccountSessionsDTO;
import com.panda.system.domain.dto.monitor.onlineuser.RevokeSessionDTO;
import com.panda.system.domain.vo.monitor.onlineuser.OnlineUserVO;
import com.panda.system.domain.vo.monitor.onlineuser.OnlineUserStatsVO;
import com.panda.security.auth.StpSystem;
import com.panda.system.application.service.monitor.SystemOnlineUserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 在线会话管理
 *
 * @author Panda
 */
@RestController
@Validated
@Tag(name = "在线会话管理")
@RequiredArgsConstructor
@RequestMapping("/system/monitor/online-session")
public class SystemOnlineUserController {

    private final SystemOnlineUserService systemOnlineUserService;

    @GetMapping("/page")
    @Operation(operationId = "1", summary = "分页查询在线会话")
    @SaCheckPermission(value = "monitor:onlineUser:page", type = StpSystem.LOGIN_TYPE)
    @ApiLog(value = "分页查询在线会话", recordResponseBody = false)
    public CommonResult<PageResult<OnlineUserVO>> pageQuery(
            @Parameter(description = "查询参数") @Validated OnlineUserQueryDTO queryDTO) {
        return CommonResult.data(systemOnlineUserService.pageQuery(queryDTO));
    }

    @GetMapping("/statistics")
    @Operation(operationId = "3", summary = "查询在线会话统计")
    @SaCheckPermission(value = "monitor:onlineUser:page", type = StpSystem.LOGIN_TYPE)
    @ApiLog(value = "查询在线会话统计", recordResponseBody = false)
    public CommonResult<OnlineUserStatsVO> getStats() {
        return CommonResult.data(systemOnlineUserService.getStats());
    }

    @PostMapping("/revoke")
    @Operation(operationId = "2", summary = "撤销单个在线会话")
    @SaCheckPermission(value = "monitor:onlineUser:forceLogout", type = StpSystem.LOGIN_TYPE)
    @ApiLog("撤销单个在线会话")
    public CommonResult<Boolean> revokeSession(@Valid @RequestBody RevokeSessionDTO request) {
        return CommonResult.status(systemOnlineUserService.revokeSession(request.getSessionId()));
    }

    @PostMapping("/revoke-all")
    @Operation(operationId = "4", summary = "撤销账号全部在线会话")
    @SaCheckPermission(value = "monitor:onlineUser:forceLogout", type = StpSystem.LOGIN_TYPE)
    @ApiLog("撤销账号全部在线会话")
    public CommonResult<Boolean> revokeAll(@Valid @RequestBody RevokeAccountSessionsDTO request) {
        return CommonResult.status(systemOnlineUserService.revokeAll(request.getUserId()));
    }
}
