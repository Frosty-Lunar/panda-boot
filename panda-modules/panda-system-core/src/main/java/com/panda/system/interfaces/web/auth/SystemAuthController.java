package com.panda.system.interfaces.web.auth;

import com.panda.api.log.ApiLog;
import com.panda.common.result.CommonResult;
import com.panda.common.entity.PageParam;
import com.panda.common.entity.PageResult;
import com.panda.system.domain.dto.auth.SystemLoginRequest;
import com.panda.system.domain.dto.auth.SystemRefreshRequest;
import com.panda.system.domain.dto.auth.UpdatePasswordRequest;
import com.panda.system.domain.dto.auth.UpdateProfileRequest;
import com.panda.system.domain.vo.auth.SystemLoginResponse;
import com.panda.system.domain.vo.auth.SystemUserInfoResponse;
import com.panda.api.log.LoginLogVO;
import com.panda.system.application.service.auth.SystemAuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 管理端-认证管理
 *
 * @author Panda
 */
@RestController
@Tag(name = "管理端-认证管理")
@RequiredArgsConstructor
@RequestMapping("/system/auth")
public class SystemAuthController {

    private final SystemAuthService systemAuthService;

    @PostMapping("/login")
    @Operation(summary = "管理员登录")
    @ApiLog(value = "管理员登录", sensitiveFields = {"password"})
    public CommonResult<SystemLoginResponse> login(
            @Validated @RequestBody SystemLoginRequest request,
            HttpServletRequest httpRequest) {
        return CommonResult.data(systemAuthService.login(request, httpRequest));
    }

    @PostMapping("/refresh")
    @Operation(summary = "刷新登录态（双 token：refreshToken 换新 accessToken）")
    @ApiLog(value = "刷新登录态", sensitiveFields = {"refreshToken"})
    public CommonResult<SystemLoginResponse> refresh(
            @Validated @RequestBody SystemRefreshRequest request,
            HttpServletRequest httpRequest) {
        return CommonResult.data(systemAuthService.refresh(request.getRefreshToken(), request.getDeviceId(), httpRequest));
    }

    @GetMapping("/info")
    @Operation(summary = "获取当前管理员信息")
    public CommonResult<SystemUserInfoResponse> getLoginUserInfo() {
        return CommonResult.data(systemAuthService.getLoginUserInfo());
    }

    @GetMapping("/codes")
    @Operation(summary = "获取权限码列表")
    public CommonResult<List<String>> getPermissionCodes() {
        return CommonResult.data(systemAuthService.getPermissionCodes());
    }

    @GetMapping("/login-logs")
    @Operation(summary = "获取当前管理员登录历史")
    @ApiLog(value = "获取当前管理员登录历史", recordResponseBody = false)
    public CommonResult<PageResult<LoginLogVO>> getMyLoginLogs(@Validated PageParam pageParam) {
        return CommonResult.data(systemAuthService.getMyLoginLogs(pageParam));
    }

    @PostMapping("/logout")
    @Operation(summary = "管理员退出")
    @ApiLog("管理员退出")
    public CommonResult<Void> logout() {
        systemAuthService.logout();
        return CommonResult.success("退出成功");
    }


    @PutMapping("/profile")
    @Operation(summary = "更新个人信息")
    @ApiLog("更新个人信息")
    public CommonResult<Void> updateProfile(@Validated @RequestBody UpdateProfileRequest request) {
        systemAuthService.updateProfile(request);
        return CommonResult.success("更新成功");
    }

    @PutMapping("/password")
    @Operation(summary = "修改密码")
    @ApiLog(value = "修改密码", sensitiveFields = {"oldPassword", "newPassword", "confirmPassword"})
    public CommonResult<Void> updatePassword(@Validated @RequestBody UpdatePasswordRequest request) {
        systemAuthService.updatePassword(request);
        return CommonResult.success("密码修改成功");
    }
}
