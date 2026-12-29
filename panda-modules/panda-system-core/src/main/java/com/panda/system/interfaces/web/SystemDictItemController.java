package com.panda.system.interfaces.web;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.hutool.core.collection.CollUtil;
import com.panda.api.log.ApiLog;
import com.panda.common.entity.BatchIdsRequest;
import com.panda.common.entity.PageResult;
import com.panda.common.result.CommonResult;
import com.panda.system.domain.dto.dict.AddSystemDictItemDTO;
import com.panda.system.domain.dto.dict.QuerySystemDictItemDTO;
import com.panda.system.domain.dto.dict.UpdateSystemDictItemDTO;
import com.panda.system.domain.vo.dict.FindSystemDictItemVO;
import com.panda.system.domain.vo.dict.QueryAllSystemDictVO;
import com.panda.system.domain.vo.dict.QuerySystemDictItemVO;
import com.panda.security.auth.StpSystem;
import com.panda.system.application.service.SystemDictItemService;
import com.panda.common.util.ThrowUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.List;

@Tag(name = "管理后台 - 字典项")
@RestController
@Validated
@RequiredArgsConstructor
@RequestMapping("/system/dict-item")
public class SystemDictItemController {
    private final SystemDictItemService systemDictItemService;

    @GetMapping("/all")
    @Operation(operationId = "1", summary = "获得全部启用字典数据列表")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = "system:dict_item:queryAllSystemDict")
    @ApiLog(value = "获得全部启用字典数据列表", recordResponseBody = false)
    public CommonResult<List<QueryAllSystemDictVO>> listAllEnabledDictItems() {
        return CommonResult.data(systemDictItemService.listAllEnabledDictItems());
    }

    @GetMapping("/by-type-codes")
    @Operation(operationId = "2", summary = "根据字典类型编码批量获得字典数据列表")
    @ApiLog(value = "根据字典类型编码批量获得字典数据列表", recordResponseBody = false)
    public CommonResult<List<QueryAllSystemDictVO>> listDictItemsByTypeCodes(
            @RequestParam("codes") @Size(max = 10_000, message = "字典类型编码参数长度不能超过10000个字符") String codes) {
        List<String> typeCodes = Arrays.stream(codes.split(","))
                .map(String::trim)
                .filter(code -> !code.isEmpty())
                .distinct()
                .toList();
        ThrowUtil.throwIf(CollUtil.size(typeCodes) > 100, "一次最多查询100个字典类型编码");
        return CommonResult.data(systemDictItemService.listDictItemsByTypeCodes(typeCodes));
    }

    @GetMapping("/version")
    @Operation(operationId = "5", summary = "获得字典数据版本号", description = "客户端用于校验本地字典缓存是否仍然新鲜")
    @ApiLog(value = "获得字典数据版本号", recordResponseBody = false)
    public CommonResult<Long> getDictDataVersion() {
        return CommonResult.data(systemDictItemService.getDictDataVersion());
    }

    @PostMapping("/page")
    @Operation(operationId = "3", summary = "获得字典项分页列表")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = "system:dict_item:querySystemDictItem")
    @ApiLog(value = "查询字典项列表", recordResponseBody = false)
    public CommonResult<PageResult<QuerySystemDictItemVO>> pageDictItems(@Valid @RequestBody QuerySystemDictItemDTO querySystemDictItemDTO) {
        return CommonResult.data(systemDictItemService.pageDictItems(querySystemDictItemDTO));
    }

    @PostMapping("/refresh-cache")
    @Operation(operationId = "4", summary = "刷新字典缓存")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = "system:dict_item:updateSystemDictItem")
    @ApiLog("刷新字典缓存")
    public CommonResult<Boolean> refreshDictCache() {
        return CommonResult.data(systemDictItemService.refreshDictCache());
    }


    @GetMapping("/{id}")
    @Operation(operationId = "6", summary = "查询字典项详情")
    @Parameter(name = "id", description = "编号", required = true, example = "1024")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = "system:dict_item:findSystemDictItem")
    @ApiLog("查询字典项详情")
    public CommonResult<FindSystemDictItemVO> getDictItem(@PathVariable @Positive Long id) {
        return CommonResult.data(systemDictItemService.getDictItem(id));
    }

    @PostMapping
    @Operation(operationId = "7", summary = "创建字典项")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = "system:dict_item:addSystemDictItem")
    @ApiLog("创建字典项")
    public CommonResult<Boolean> createDictItem(@Validated @RequestBody AddSystemDictItemDTO addSystemDictItemDTO) {
        return CommonResult.data(systemDictItemService.createDictItem(addSystemDictItemDTO));
    }

    @PutMapping("/{id}")
    @Operation(operationId = "8", summary = "修改字典项")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = "system:dict_item:updateSystemDictItem")
    @ApiLog("修改字典项")
    public CommonResult<Boolean> updateDictItem(@PathVariable @Positive Long id, @Validated @RequestBody UpdateSystemDictItemDTO updateSystemDictItemDTO) {
        return CommonResult.data(systemDictItemService.updateDictItem(id, updateSystemDictItemDTO));
    }

    @DeleteMapping("/{id}")
    @Operation(operationId = "9", summary = "删除字典项")
    @Parameter(name = "id", description = "编号", required = true, example = "1024")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = "system:dict_item:deleteSystemDictItem")
    @ApiLog("删除字典项")
    public CommonResult<Boolean> deleteDictItem(@PathVariable @Positive Long id) {
        return CommonResult.data(systemDictItemService.deleteDictItem(id));
    }

    @DeleteMapping("/batch")
    @Operation(operationId = "10", summary = "批量删除字典项")
    @Parameter(name = "ids", description = "编号列表", required = true)
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = "system:dict_item:batchDeleteSystemDictItem")
    @ApiLog("批量删除字典项")
    public CommonResult<Boolean> deleteDictItems(@Validated @RequestBody BatchIdsRequest request) {
        return CommonResult.data(systemDictItemService.deleteDictItems(request.ids()));
    }
}
