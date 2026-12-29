package com.panda.system.interfaces.web.monitor;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.panda.api.log.ApiLog;
import com.panda.common.constant.PermissionConstants;
import com.panda.common.result.CommonResult;
import com.panda.system.domain.dto.monitor.DeleteCacheKeysRequest;
import com.panda.system.domain.vo.monitor.cache.CacheMonitorSnapshot;
import com.panda.security.auth.StpSystem;
import com.panda.system.application.service.monitor.CacheMonitorService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 缓存监控控制器。
 */
@Tag(name = "缓存监控", description = "缓存监控和管理接口")
@RestController
@RequestMapping("/system/monitor/cache")
@RequiredArgsConstructor
@Validated
public class CacheMonitorController {

    private final CacheMonitorService cacheMonitorService;

    @Operation(summary = "获取缓存轻量快照", description = "仅使用 Redis INFO 的实时监控快照，不执行键扫描或高成本诊断")
    @GetMapping("/snapshot")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = PermissionConstants.MONITOR_CACHE_STATS)
    @ApiLog(value = "获取缓存轻量快照", recordResponseBody = false)
    public CommonResult<CacheMonitorSnapshot> getSnapshot() {
        return CommonResult.data(cacheMonitorService.getSnapshot());
    }

    @Operation(summary = "获取缓存概览", description = "获取缓存系统的整体概览信息")
    @GetMapping("/overview")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = PermissionConstants.MONITOR_CACHE_OVERVIEW)
    @ApiLog(value = "获取缓存概览", recordResponseBody = false)
    public CommonResult<Map<String, Object>> getCacheOverview() {
        return CommonResult.success("获取缓存概览成功", cacheMonitorService.getCacheOverview());
    }

    @Operation(summary = "获取缓存统计", description = "获取缓存的统计数据")
    @GetMapping("/stats")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = PermissionConstants.MONITOR_CACHE_STATS)
    @ApiLog(value = "获取缓存统计", recordResponseBody = false)
    public CommonResult<Map<String, Object>> getCacheStats() {
        return CommonResult.success("获取缓存统计成功", cacheMonitorService.getCacheStats());
    }

    @Operation(summary = "获取缓存配置", description = "获取缓存系统的配置信息")
    @GetMapping("/config")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = PermissionConstants.MONITOR_CACHE_CONFIG)
    @ApiLog(value = "获取缓存配置", recordResponseBody = false)
    public CommonResult<Map<String, Object>> getCacheConfig() {
        return CommonResult.success("获取缓存配置成功", cacheMonitorService.getCacheConfig());
    }

    @Operation(summary = "获取缓存健康状态", description = "检查缓存系统的健康状态")
    @GetMapping("/health")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = PermissionConstants.MONITOR_CACHE_HEALTH)
    @ApiLog(value = "获取缓存健康状态", recordResponseBody = false)
    public CommonResult<Map<String, Object>> getCacheHealth() {
        return CommonResult.success("获取健康状态成功", cacheMonitorService.getCacheHealth());
    }

    @Operation(summary = "按模式搜索键", description = "按模式搜索当前系统缓存键列表")
    @GetMapping("/keys")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = PermissionConstants.MONITOR_CACHE_QUERY)
    @ApiLog(value = "按模式搜索键", recordResponseBody = false)
    public CommonResult<Map<String, Object>> getKeysByPattern(
            @Parameter(description = "匹配模式")
            @RequestParam(defaultValue = "*") @NotBlank(message = "匹配模式不能为空") @Size(max = 512, message = "匹配模式长度不能超过512个字符") String pattern,
            @Parameter(description = "返回数量限制")
            @RequestParam(defaultValue = "100") @Min(value = 1, message = "返回数量最少为1") @Max(value = 1000, message = "返回数量最多为1000") int limit) {
        return CommonResult.success("搜索键成功", cacheMonitorService.getKeysByPattern(pattern, limit));
    }

    @Operation(summary = "获取键元数据", description = "获取指定缓存键的类型、TTL、内存占用等元数据；不返回缓存值")
    @GetMapping("/key-detail")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = PermissionConstants.MONITOR_CACHE_QUERY)
    @ApiLog(value = "获取键元数据", recordResponseBody = false)
    public CommonResult<Map<String, Object>> getKeyDetail(
            @Parameter(description = "键名")
            @RequestParam @NotBlank(message = "缓存键不能为空") @Size(max = 512, message = "缓存键长度不能超过512个字符") String keyName) {
        return CommonResult.success("获取键详情成功", cacheMonitorService.getKeyDetail(keyName));
    }

    @Operation(summary = "清空指定缓存", description = "清空指定名称的缓存")
    @PostMapping("/clear/{cacheName}")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = PermissionConstants.MONITOR_CACHE_CLEAR)
    @ApiLog("清空指定缓存")
    public CommonResult<String> clearCache(
            @Parameter(description = "缓存名称")
            @PathVariable @NotBlank(message = "缓存名称不能为空") @Size(max = 128, message = "缓存名称长度不能超过128个字符") String cacheName) {
        cacheMonitorService.clearCache(cacheName);
        return CommonResult.success("缓存 " + cacheName + " 清空成功");
    }

    @Operation(summary = "按模式清空缓存", description = "仅在匹配键不超过1000且扫描完成时删除")
    @PostMapping("/clear-pattern")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = PermissionConstants.MONITOR_CACHE_CLEAR)
    @ApiLog("按模式清空缓存")
    public CommonResult<Map<String, Object>> clearByPattern(
            @Parameter(description = "匹配模式")
            @RequestParam @NotBlank(message = "匹配模式不能为空") @Size(max = 512, message = "匹配模式长度不能超过512个字符") String pattern) {
        return CommonResult.success("按模式清空缓存成功", Map.of("deletedCount", cacheMonitorService.clearByPattern(pattern)));
    }

    @Operation(summary = "批量删除指定键", description = "单次最多删除1000个当前系统缓存键")
    @PostMapping("/keys/delete")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = PermissionConstants.MONITOR_CACHE_CLEAR)
    @ApiLog("批量删除缓存键")
    public CommonResult<Map<String, Object>> deleteKeys(@Valid @RequestBody DeleteCacheKeysRequest request) {
        return CommonResult.success("批量删除成功", Map.of("deletedCount", cacheMonitorService.deleteKeys(request.getKeys())));
    }

    @Operation(summary = "清空所有系统缓存", description = "清空当前系统缓存命名空间中的所有缓存")
    @PostMapping("/clear-all")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = PermissionConstants.MONITOR_CACHE_CLEAR_ALL)
    @ApiLog("清空所有系统缓存")
    public CommonResult<String> clearAllCache() {
        cacheMonitorService.clearAllCache();
        return CommonResult.success("所有缓存清空成功");
    }
}
