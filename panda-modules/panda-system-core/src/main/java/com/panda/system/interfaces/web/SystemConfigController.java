package com.panda.system.interfaces.web;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.panda.api.log.ApiLog;
import com.panda.common.entity.BatchIdsRequest;
import com.panda.common.entity.PageResult;
import com.panda.common.result.CommonResult;
import com.panda.system.domain.dto.config.AddSystemConfigDTO;
import com.panda.system.domain.dto.config.QuerySystemConfigDTO;
import com.panda.system.domain.dto.config.UpdateSystemConfigDTO;
import com.panda.system.domain.vo.config.FindSystemConfigVO;
import com.panda.system.domain.vo.config.QuerySystemConfigVO;
import com.panda.security.auth.StpSystem;
import com.panda.system.application.service.SystemConfigService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "管理后台 - 系统配置")
@RestController
@Validated
@RequiredArgsConstructor
@RequestMapping("/system/config")
public class SystemConfigController {
    private final SystemConfigService systemConfigService;

    @PostMapping("/page")
    @Operation(operationId = "1", summary = "获得系统配置分页列表")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = "system:config:querySystemConfig")
    @ApiLog(value = "查询系统配置列表", recordResponseBody = false)
    public CommonResult<PageResult<QuerySystemConfigVO>> pageConfigs(@Valid @RequestBody QuerySystemConfigDTO querySystemConfigDTO) {
        return CommonResult.data(systemConfigService.pageConfigs(querySystemConfigDTO));
    }

    @GetMapping("/{id}")
    @Operation(operationId = "2", summary = "获取系统配置详情")
    @Parameter(name = "id", description = "编号", required = true, example = "1024")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = "system:config:findSystemConfig")
    @ApiLog("获取系统配置详情")
    public CommonResult<FindSystemConfigVO> getConfig(@PathVariable @Positive Long id) {
        return CommonResult.data(systemConfigService.getConfig(id));
    }

    @PostMapping
    @Operation(operationId = "3", summary = "创建系统配置")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = "system:config:addSystemConfig")
    @ApiLog("创建系统配置")
    public CommonResult<Boolean> createConfig(@Validated @RequestBody AddSystemConfigDTO addSystemConfigDTO) {
        return CommonResult.data(systemConfigService.createConfig(addSystemConfigDTO));
    }

    @PutMapping("/{id}")
    @Operation(operationId = "4", summary = "修改系统配置")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = "system:config:updateSystemConfig")
    @ApiLog("修改系统配置")
    public CommonResult<Boolean> updateConfig(@PathVariable @Positive Long id, @Validated @RequestBody UpdateSystemConfigDTO updateSystemConfigDTO) {
        return CommonResult.data(systemConfigService.updateConfig(id, updateSystemConfigDTO));
    }

    @DeleteMapping("/{id}")
    @Operation(operationId = "5", summary = "删除系统配置")
    @Parameter(name = "id", description = "编号", required = true, example = "1024")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = "system:config:deleteSystemConfig")
    @ApiLog("删除系统配置")
    public CommonResult<Boolean> deleteConfig(@PathVariable @Positive Long id) {
        return CommonResult.data(systemConfigService.deleteConfig(id));
    }

    @DeleteMapping("/batch")
    @Operation(operationId = "6", summary = "批量删除系统配置")
    @Parameter(name = "ids", description = "编号列表", required = true)
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = "system:config:batchDeleteSystemConfig")
    @ApiLog("批量删除系统配置")
    public CommonResult<Boolean> deleteConfigs(@Validated @RequestBody BatchIdsRequest request) {
        return CommonResult.data(systemConfigService.deleteConfigs(request.ids()));
    }

    @GetMapping("/export")
    @Operation(operationId = "7", summary = "导出系统配置")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = "system:config:exportExcel")
    @ApiLog(value = "导出系统配置", recordResponseBody = false)
    public void exportExcel(HttpServletResponse response, @Valid QuerySystemConfigDTO querySystemConfigDTO) {
        systemConfigService.exportExcel(response, querySystemConfigDTO);
    }

    @GetMapping("/groups")
    @Operation(operationId = "8", summary = "获得配置分组列表")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = "system:config:querySystemConfig")
    @ApiLog(value = "获得配置分组列表", recordResponseBody = false)
    public CommonResult<List<String>> listGroups() {
        return CommonResult.data(systemConfigService.listGroups());
    }
}
