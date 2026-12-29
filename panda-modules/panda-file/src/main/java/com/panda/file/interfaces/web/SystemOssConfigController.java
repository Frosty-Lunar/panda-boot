package com.panda.file.interfaces.web;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.panda.api.log.ApiLog;
import com.panda.common.constant.PermissionConstants;
import com.panda.common.entity.PageResult;
import com.panda.common.result.CommonResult;
import com.panda.file.domain.dto.oss.AddSystemOssConfigDTO;
import com.panda.file.domain.dto.oss.QuerySystemOssConfigDTO;
import com.panda.file.domain.dto.oss.UpdateSystemOssConfigDTO;
import com.panda.file.domain.dto.oss.UpdateSystemOssConfigStatusDTO;
import com.panda.file.domain.vo.oss.FindSystemOssConfigVO;
import com.panda.file.domain.vo.oss.LocalDirBrowseVO;
import com.panda.file.domain.vo.oss.OssHealthCheckVO;
import com.panda.file.domain.vo.oss.QuerySystemOssConfigVO;
import com.panda.security.auth.StpSystem;
import com.panda.file.application.service.ActiveStorageService;
import com.panda.file.application.service.ObjectStorageHealthService;
import com.panda.file.application.service.SystemOssConfigService;
import com.panda.common.util.ThrowUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "管理后台 - OSS 配置")
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/system/oss-config")
public class SystemOssConfigController {

    private final SystemOssConfigService systemOssConfigService;
    private final ActiveStorageService activeStorageService;
    private final ObjectProvider<ObjectStorageHealthService> objectStorageHealthServiceProvider;

    @PostMapping("/page")
    @Operation(operationId = "1", summary = "获得 OSS 配置分页列表")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = PermissionConstants.SYSTEM_OSS_CONFIG_QUERY)
    @ApiLog(value = "查询 OSS 配置列表", recordResponseBody = false)
    public CommonResult<PageResult<QuerySystemOssConfigVO>> pageOssConfigs(@Valid @RequestBody QuerySystemOssConfigDTO dto) {
        return CommonResult.data(systemOssConfigService.pageOssConfigs(dto));
    }

    @GetMapping("/{id}")
    @Operation(operationId = "2", summary = "获取 OSS 配置详情")
    @Parameter(name = "id", description = "OSS 配置 ID", required = true, example = "1024")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = PermissionConstants.SYSTEM_OSS_CONFIG_FIND)
    @ApiLog("获取 OSS 配置详情")
    public CommonResult<FindSystemOssConfigVO> getOssConfig(@PathVariable @Positive Long id) {
        return CommonResult.data(systemOssConfigService.getOssConfig(id));
    }

    @PostMapping
    @Operation(operationId = "3", summary = "创建 OSS 配置")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = PermissionConstants.SYSTEM_OSS_CONFIG_ADD)
    @ApiLog(value = "创建存储配置", sensitiveFields = {"accessKeySecret", "localRootPath"})
    public CommonResult<Boolean> createOssConfig(@Valid @RequestBody AddSystemOssConfigDTO dto) {
        return CommonResult.data(systemOssConfigService.createOssConfig(dto));
    }

    @PutMapping("/{id}")
    @Operation(operationId = "4", summary = "修改 OSS 配置")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = PermissionConstants.SYSTEM_OSS_CONFIG_UPDATE)
    @ApiLog(value = "修改存储配置", sensitiveFields = {"accessKeySecret", "localRootPath"})
    public CommonResult<Boolean> updateOssConfig(@PathVariable @Positive Long id,
                                                 @Valid @RequestBody UpdateSystemOssConfigDTO dto) {
        return CommonResult.data(systemOssConfigService.updateOssConfig(id, dto));
    }

    @DeleteMapping("/{id}")
    @Operation(operationId = "5", summary = "删除 OSS 配置")
    @Parameter(name = "id", description = "OSS 配置 ID", required = true, example = "1024")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = PermissionConstants.SYSTEM_OSS_CONFIG_DELETE)
    @ApiLog("删除 OSS 配置")
    public CommonResult<Boolean> deleteOssConfig(@PathVariable @Positive Long id) {
        return CommonResult.data(systemOssConfigService.deleteOssConfig(id));
    }

    @PutMapping("/{id}/status")
    @Operation(operationId = "6", summary = "启用或停用 OSS 配置")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = PermissionConstants.SYSTEM_OSS_CONFIG_UPDATE_STATUS)
    @ApiLog("启用或停用 OSS 配置")
    public CommonResult<Boolean> updateOssConfigStatus(@PathVariable @Positive Long id,
                                                       @Valid @RequestBody UpdateSystemOssConfigStatusDTO dto) {
        return CommonResult.data(systemOssConfigService.updateOssConfigStatus(id, dto.getStatus()));
    }

    @PutMapping("/{id}/activate")
    @Operation(operationId = "7", summary = "设为活动存储")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = PermissionConstants.SYSTEM_OSS_CONFIG_ACTIVATE)
    @ApiLog(value = "设为活动存储", recordResponseBody = false)
    public CommonResult<Boolean> activateStorage(@PathVariable @Positive Long id) {
        activeStorageService.activate(id);
        return CommonResult.data(true);
    }

    @GetMapping("/local-dirs")
    @Operation(operationId = "10", summary = "浏览服务器目录(本地存储根目录选择)")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = PermissionConstants.SYSTEM_OSS_CONFIG_QUERY)
    public CommonResult<LocalDirBrowseVO> listLocalDirectories(
            @Parameter(description = "目录绝对路径;留空列出文件系统根驱动器") @RequestParam(required = false)
            String path) {
        return CommonResult.data(systemOssConfigService.listLocalDirectories(path));
    }

    @PostMapping("/{id}/check")
    @Operation(operationId = "8", summary = "检测单个存储配置")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = PermissionConstants.SYSTEM_OSS_CONFIG_CHECK)
    @ApiLog(value = "检测单个 OSS 配置", recordResponseBody = false)
    public CommonResult<OssHealthCheckVO> checkOne(@PathVariable @Positive Long id) {
        return CommonResult.data(getHealthService().checkOne(id));
    }

    @PostMapping("/check-all")
    @Operation(operationId = "9", summary = "检测全部启用存储配置")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = PermissionConstants.SYSTEM_OSS_CONFIG_CHECK)
    @ApiLog(value = "检测全部启用 OSS 配置", recordResponseBody = false)
    public CommonResult<List<OssHealthCheckVO>> checkAllEnabled() {
        return CommonResult.data(getHealthService().checkAllEnabled());
    }

    private ObjectStorageHealthService getHealthService() {
        ObjectStorageHealthService service = objectStorageHealthServiceProvider.getIfAvailable();
        ThrowUtil.requireNonNull(service, "OSS 健康检测服务尚未就绪！");
        return service;
    }
}
