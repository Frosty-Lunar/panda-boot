package com.panda.system.interfaces.web;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.panda.api.log.ApiLog;
import com.panda.common.entity.BatchIdsRequest;
import com.panda.common.entity.PageResult;
import com.panda.common.result.CommonResult;
import com.panda.system.domain.dto.role.AddSystemRoleDTO;
import com.panda.system.domain.dto.role.QuerySystemRoleDTO;
import com.panda.system.domain.dto.role.UpdateSystemRoleDTO;
import com.panda.system.domain.vo.role.FindSystemRoleVO;
import com.panda.system.domain.vo.role.GetAllSystemRoleVO;
import com.panda.system.domain.vo.role.QuerySystemRoleVO;
import com.panda.security.auth.StpSystem;
import com.panda.system.application.service.SystemRoleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@Validated
@Tag(name = "角色管理")
@RequiredArgsConstructor
@RequestMapping("/system/role")
public class SystemRoleController {
    private final SystemRoleService systemRoleService;

    @PostMapping("/querySystemRole")
    @Operation(operationId = "1", summary = "分页查询角色列表")
    @SaCheckPermission(value = "system:role:querySystemRole", type = StpSystem.LOGIN_TYPE)
    @ApiLog(value = "查询角色列表", recordResponseBody = false)
    public CommonResult<PageResult<QuerySystemRoleVO>> querySystemRole(@Valid @RequestBody QuerySystemRoleDTO querySystemRoleDTO) {
        return CommonResult.data(systemRoleService.querySystemRole(querySystemRoleDTO));
    }

    @GetMapping("/findSystemRole/{id}")
    @Operation(operationId = "2", summary = "查找角色")
    @SaCheckPermission(value = "system:role:findSystemRole", type = StpSystem.LOGIN_TYPE)
    @ApiLog("查找角色")
    public CommonResult<FindSystemRoleVO> findSystemRole(@PathVariable @Positive Long id) {
        return CommonResult.data(systemRoleService.findSystemRole(id));
    }

    @PostMapping("/addSystemRole")
    @Operation(operationId = "3", summary = "新增角色")
    @SaCheckPermission(value = "system:role:addSystemRole", type = StpSystem.LOGIN_TYPE)
    @ApiLog("新增角色")
    public CommonResult<Boolean> addSystemRole(@Validated @RequestBody AddSystemRoleDTO addSystemRoleDTO) {
        return CommonResult.data(systemRoleService.addSystemRole(addSystemRoleDTO));
    }

    @PutMapping("/updateSystemRole")
    @Operation(operationId = "4", summary = "编辑角色")
    @SaCheckPermission(value = "system:role:updateSystemRole", type = StpSystem.LOGIN_TYPE)
    @ApiLog("编辑角色")
    public CommonResult<Boolean> updateSystemRole(@Validated @RequestBody UpdateSystemRoleDTO updateSystemRoleDTO) {
        return CommonResult.data(systemRoleService.updateSystemRole(updateSystemRoleDTO));
    }

    @DeleteMapping("/deleteSystemRole/{id}")
    @Operation(operationId = "5", summary = "删除角色")
    @SaCheckPermission(value = "system:role:deleteSystemRole", type = StpSystem.LOGIN_TYPE)
    @ApiLog("删除角色")
    public CommonResult<Boolean> deleteSystemRole(@PathVariable @Positive Long id) {
        return CommonResult.data(systemRoleService.deleteSystemRole(id));
    }

    @DeleteMapping("/batchDeleteSystemRole")
    @Operation(operationId = "6", summary = "批量删除角色")
    @SaCheckPermission(value = "system:role:batchDeleteSystemRole", type = StpSystem.LOGIN_TYPE)
    @ApiLog("批量删除角色")
    public CommonResult<Boolean> batchDeleteSystemRole(@Validated @RequestBody BatchIdsRequest request) {
        return CommonResult.data(systemRoleService.batchDeleteSystemRole(request.ids()));
    }

    @GetMapping("/exportExcel")
    @Operation(operationId = "7", summary = "导出角色列表")
    @SaCheckPermission(value = "system:role:exportExcel", type = StpSystem.LOGIN_TYPE)
    @ApiLog(value = "导出角色列表", recordResponseBody = false)
    public void exportExcel(HttpServletResponse response, @Valid QuerySystemRoleDTO querySystemRoleDTO) {
        systemRoleService.exportExcel(response, querySystemRoleDTO);
    }

    @GetMapping("/getAllSystemRole")
    @Operation(operationId = "8", summary = "查询所有角色列表")
    @SaCheckPermission(value = "system:role:getAllSystemRole", type = StpSystem.LOGIN_TYPE)
    @ApiLog(value = "查询所有角色列表", recordResponseBody = false)
    public CommonResult<List<GetAllSystemRoleVO>> getAllSystemRole() {
        return CommonResult.data(systemRoleService.getAllSystemRole());
    }
}
