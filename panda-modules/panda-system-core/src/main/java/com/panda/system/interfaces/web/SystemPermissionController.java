package com.panda.system.interfaces.web;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.panda.api.log.ApiLog;
import com.panda.common.result.CommonResult;
import com.panda.system.domain.dto.permission.AssignRoleMenuDTO;
import com.panda.security.auth.StpSystem;
import com.panda.system.application.service.SystemPermissionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Set;

@RestController
@Validated
@Tag(name = "权限管理")
@RequiredArgsConstructor
@RequestMapping("/system/permission")
public class SystemPermissionController {
    private final SystemPermissionService systemPermissionService;

    @GetMapping("/queryRoleMenus")
    @Operation(operationId = "1", summary = "获得角色拥有的菜单编号")
    @SaCheckPermission(value = "system:permission:assignRoleMenu", type = StpSystem.LOGIN_TYPE)
    @ApiLog("查询角色菜单权限")
    public CommonResult<Set<Long>> queryRoleMenus(
            @RequestParam @NotNull(message = "角色编号不能为空") @Positive(message = "角色编号必须为正整数") Long roleId) {
        return CommonResult.data(systemPermissionService.queryRoleMenus(roleId));
    }

    @Operation(operationId = "2", summary = "赋予角色菜单")
    @PostMapping("/assignRoleMenu")
    @SaCheckPermission(value = "system:permission:assignRoleMenu", type = StpSystem.LOGIN_TYPE)
    @ApiLog("赋予角色菜单权限")
    public CommonResult<Boolean> assignRoleMenu(@Validated @RequestBody AssignRoleMenuDTO assignRoleMenuDTO) {
        return CommonResult.data(systemPermissionService.assignRoleMenu(assignRoleMenuDTO));
    }
}
