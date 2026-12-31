package com.panda.system.interfaces.web;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.panda.api.log.ApiLog;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import com.panda.common.constant.CommonStatusEnum;
import com.panda.common.entity.BatchIdsRequest;
import com.panda.common.entity.PageResult;
import com.panda.common.result.CommonResult;
import com.panda.system.domain.dto.user.AddSystemUserDTO;
import com.panda.system.domain.dto.user.QuerySystemUserDTO;
import com.panda.system.domain.dto.user.ResetUserPasswordDTO;
import com.panda.system.domain.dto.user.UpdateSystemUserDTO;
import com.panda.system.domain.dto.user.UpdateUserRolesDTO;
import com.panda.system.domain.dto.user.UpdateUserStatusDTO;
import com.panda.system.domain.vo.role.GetAllSystemRoleVO;
import com.panda.system.domain.vo.user.QuerySystemUserVO;
import com.panda.system.domain.vo.user.SimpleSystemUserVO;
import com.panda.system.domain.vo.user.UserImportTemplateVO;
import com.panda.system.domain.vo.user.UserRoleSummaryVO;
import com.panda.security.auth.StpSystem;
import com.panda.system.application.service.SystemRoleService;
import com.panda.system.application.service.SystemUsersService;
import com.panda.system.application.service.impl.SystemUserAdvancedQueryBuilder;
import com.panda.system.application.service.impl.SystemUserAdvancedQueryBuilder.FilterField;
import com.panda.common.util.ExcelUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.Parameters;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Collections;
import java.util.List;

@RestController
@Validated
@Tag(name = "用户管理")
@RequiredArgsConstructor
@RequestMapping("/system/users")
public class SystemUserController {
    private final SystemUsersService systemUsersService;
    private final SystemRoleService systemRoleService;
    private final SystemUserAdvancedQueryBuilder advancedQueryBuilder;

    @GetMapping("/filter-fields")
    @Operation(summary = "查询用户列表筛选字段")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = "system:user:querySystemUser")
    public CommonResult<List<FilterField>> filterFields() {
        return CommonResult.data(advancedQueryBuilder.filterFields());
    }

    @PostMapping("/page")
    @Operation(operationId = "1", summary = "分页查询用户列表")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = "system:user:querySystemUser")
    @ApiLog(value = "查询用户列表", recordResponseBody = false)
    public CommonResult<PageResult<QuerySystemUserVO>> pageUsers(@Valid @RequestBody QuerySystemUserDTO querySystemUserDTO) {
        return CommonResult.data(systemUsersService.pageUsers(querySystemUserDTO));
    }

    @GetMapping("/{id}")
    @Operation(operationId = "2", summary = "获取用户详情")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = "system:user:findSystemUser")
    @ApiLog("获取用户详情")
    public CommonResult<QuerySystemUserVO> getUser(@PathVariable @Positive Long id) {
        return CommonResult.data(systemUsersService.getUser(id));
    }

    @PostMapping
    @Operation(operationId = "3", summary = "新增用户")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = "system:user:addSystemUser")
    @ApiLog("新增用户")
    public CommonResult<Boolean> createUser(@Validated @RequestBody AddSystemUserDTO addSystemUserDTO) {
        return CommonResult.data(systemUsersService.createUser(addSystemUserDTO));
    }

    @PutMapping("/{id}")
    @Operation(operationId = "4", summary = "编辑用户")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = "system:user:updateSystemUser")
    @ApiLog("编辑用户")
    public CommonResult<Boolean> updateUser(@PathVariable @Positive Long id, @Validated @RequestBody UpdateSystemUserDTO updateSystemUserDTO) {
        updateSystemUserDTO.setId(id);
        return CommonResult.data(systemUsersService.updateUser(updateSystemUserDTO));
    }

    @DeleteMapping("/{id}")
    @Operation(operationId = "5", summary = "删除用户")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = "system:user:deleteSystemUser")
    @ApiLog("删除用户")
    public CommonResult<Boolean> deleteUser(@PathVariable @Positive Long id) {
        return CommonResult.data(systemUsersService.deleteUser(id));
    }

    @DeleteMapping("/batch")
    @Operation(operationId = "6", summary = "批量删除用户")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = "system:user:batchDeleteSystemUser")
    @ApiLog("批量删除用户")
    public CommonResult<Boolean> deleteUsers(@Validated @RequestBody BatchIdsRequest request) {
        return CommonResult.data(systemUsersService.deleteUsers(request.ids()));
    }

    @PostMapping("/export")
    @Operation(operationId = "7", summary = "导出用户列表")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = "system:user:exportExcel")
    @ApiLog(value = "导出用户列表", recordResponseBody = false)
    public void exportUsers(HttpServletResponse response,
                            @Valid @RequestBody QuerySystemUserDTO querySystemUserDTO) {
        systemUsersService.exportUsers(response, querySystemUserDTO);
    }

    @PutMapping("/{id}/password")
    @Operation(operationId = "8", summary = "重置用户密码")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = "system:user:updateUserPassword")
    @ApiLog(value = "重置用户密码", sensitiveFields = {"password", "newPassword", "confirmPassword"})
    public CommonResult<Boolean> resetUserPassword(@PathVariable @Positive Long id, @Valid @RequestBody ResetUserPasswordDTO resetUserPasswordDTO) {
        return CommonResult.data(systemUsersService.resetUserPassword(id, resetUserPasswordDTO));
    }

    @GetMapping("/import-template")
    @Operation(operationId = "9", summary = "获得导入用户模板")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = "system:user:getUserImportTemplate")
    @ApiLog(value = "获得导入用户模板", recordResponseBody = false)
    public void getUserImportTemplate(HttpServletResponse response) throws IOException {
        List<UserImportTemplateVO> userImportTemplateVoS = Collections.singletonList(
                UserImportTemplateVO.builder().username("测试导入").email("201628142@qq.com").mobile("15601691300")
                        .realName("用户姓名").sex(0).build()
        );
        ExcelUtils.write(response, "用户导入模板.xlsx", "用户列表", UserImportTemplateVO.class, userImportTemplateVoS);
    }

    @PostMapping("/import")
    @Operation(summary = "导入用户")
    @Parameters({
            @Parameter(name = "file", description = "Excel 文件", required = true),
            @Parameter(name = "updateSupport", description = "是否支持更新，默认为 false", example = "true")
    })
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = "system:user:importUser")
    @ApiLog(value = "导入用户", sensitiveFields = {"file"})
    public CommonResult<Boolean> importUsers(@RequestParam("file") MultipartFile file,
                                             @RequestParam(value = "updateSupport", required = false, defaultValue = "false") Boolean updateSupport) throws Exception {
        return CommonResult.data(systemUsersService.importUsers(file, updateSupport));
    }

    @PutMapping("/{id}/status")
    @Operation(operationId = "10", summary = "修改用户状态")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = "system:user:update-status")
    @ApiLog("修改用户状态")
    public CommonResult<Boolean> updateUserStatus(@PathVariable @Positive Long id, @Valid @RequestBody UpdateUserStatusDTO updateUserStatusDTO) {
        return CommonResult.data(systemUsersService.updateUserStatus(id, updateUserStatusDTO));
    }

    @GetMapping("/simple")
    @Operation(operationId = "11", summary = "获取通知可选用户列表")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = "system:notification:querySystemNotification")
    @ApiLog(value = "查询通知可选用户", recordResponseBody = false)
    public CommonResult<List<SimpleSystemUserVO>> listSimpleUsers(
            @RequestParam(required = false) @Size(max = 100, message = "搜索关键字长度不能超过100个字符") String keyword,
            @RequestParam(required = false) @Min(value = 1, message = "返回数量最少为1") @Max(value = 500, message = "返回数量最多为500") Integer limit) {
        return CommonResult.data(systemUsersService.listSimpleUsers(keyword, limit));
    }

    @GetMapping("/{id}/roles")
    @Operation(operationId = "12", summary = "获取用户角色列表")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = "system:permission:assignUserRole")
    @ApiLog(value = "获取用户角色列表", recordResponseBody = false)
    public CommonResult<List<UserRoleSummaryVO>> getUserRoleList(@PathVariable @Positive Long id) {
        return CommonResult.data(systemUsersService.getUserRoleList(id));
    }

    @GetMapping("/assignable-roles")
    @Operation(operationId = "13", summary = "获取可分配后台角色列表")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = "system:permission:assignUserRole")
    @ApiLog(value = "获取可分配后台角色列表", recordResponseBody = false)
    public CommonResult<List<GetAllSystemRoleVO>> getAssignableRoles() {
        return CommonResult.data(systemRoleService.getAllSystemRole());
    }

    @PutMapping("/{id}/roles")
    @Operation(operationId = "14", summary = "更新用户角色")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = "system:permission:assignUserRole")
    @ApiLog("更新用户角色")
    public CommonResult<Boolean> updateUserRoles(@PathVariable @Positive Long id, @Valid @RequestBody UpdateUserRolesDTO updateUserRolesDTO) {
        return CommonResult.data(systemUsersService.updateUserRoles(id, updateUserRolesDTO));
    }
}
