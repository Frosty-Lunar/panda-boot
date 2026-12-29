package com.panda.system.interfaces.web;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.panda.api.log.ApiLog;
import com.panda.common.entity.BatchIdsRequest;
import com.panda.common.entity.PageResult;
import com.panda.common.result.CommonResult;
import com.panda.system.domain.dto.dict.AddSystemDictTypeDTO;
import com.panda.system.domain.dto.dict.QuerySystemDictTypeDTO;
import com.panda.system.domain.dto.dict.UpdateSystemDictTypeDTO;
import com.panda.system.domain.vo.dict.FindSystemDictTypeVO;
import com.panda.system.domain.vo.dict.GetAllSystemDictTypeVO;
import com.panda.system.domain.vo.dict.QuerySystemDictTypeVO;
import com.panda.security.auth.StpSystem;
import com.panda.system.application.service.SystemDictTypeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "管理后台 - 字典类型")
@RestController
@Validated
@RequiredArgsConstructor
@RequestMapping("/system/dict-type")
public class SystemDictTypeController {
    private final SystemDictTypeService systemDictTypeService;

    @PostMapping("/page")
    @Operation(operationId = "1", summary = "获得字典类型分页列表")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = "system:dict_type:querySystemDictType")
    @ApiLog(value = "查询字典类型列表", recordResponseBody = false)
    public CommonResult<PageResult<QuerySystemDictTypeVO>> pageDictTypes(@Valid @RequestBody QuerySystemDictTypeDTO querySystemDictTypeDTO) {
        return CommonResult.data(systemDictTypeService.pageDictTypes(querySystemDictTypeDTO));
    }

    @GetMapping("/{id}")
    @Operation(operationId = "2", summary = "获取字典类型详情")
    @Parameter(name = "id", description = "编号", required = true, example = "1024")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = "system:dict_type:findSystemDictType")
    @ApiLog("获取字典类型详情")
    public CommonResult<FindSystemDictTypeVO> getDictType(@PathVariable @Positive Long id) {
        return CommonResult.data(systemDictTypeService.getDictType(id));
    }

    @PostMapping
    @Operation(operationId = "3", summary = "创建字典类型")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = "system:dict_type:addSystemDictType")
    @ApiLog("创建字典类型")
    public CommonResult<Boolean> createDictType(@Validated @RequestBody AddSystemDictTypeDTO addSystemDictTypeDTO) {
        return CommonResult.data(systemDictTypeService.createDictType(addSystemDictTypeDTO));
    }

    @PutMapping("/{id}")
    @Operation(operationId = "4", summary = "修改字典类型")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = "system:dict_type:updateSystemDictType")
    @ApiLog("修改字典类型")
    public CommonResult<Boolean> updateDictType(@PathVariable @Positive Long id, @Validated @RequestBody UpdateSystemDictTypeDTO updateSystemDictTypeDTO) {
        return CommonResult.data(systemDictTypeService.updateDictType(id, updateSystemDictTypeDTO));
    }

    @DeleteMapping("/{id}")
    @Operation(operationId = "5", summary = "删除字典类型")
    @Parameter(name = "id", description = "编号", required = true, example = "1024")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = "system:dict_type:deleteSystemDictType")
    @ApiLog("删除字典类型")
    public CommonResult<Boolean> deleteDictType(@PathVariable @Positive Long id) {
        return CommonResult.data(systemDictTypeService.deleteDictType(id));
    }

    @DeleteMapping("/batch")
    @Operation(operationId = "6", summary = "批量删除字典类型")
    @Parameter(name = "ids", description = "编号列表", required = true)
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = "system:dict_type:batchDeleteSystemDictType")
    @ApiLog("批量删除字典类型")
    public CommonResult<Boolean> deleteDictTypes(@Validated @RequestBody BatchIdsRequest request) {
        return CommonResult.data(systemDictTypeService.deleteDictTypes(request.ids()));
    }

    @GetMapping("/all")
    @Operation(operationId = "7", summary = "获得全部字典类型列表")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = "system:dict_type:getAllSystemDictType")
    @ApiLog(value = "获得全部字典类型列表", recordResponseBody = false)
    public CommonResult<List<GetAllSystemDictTypeVO>> listDictTypes() {
        return CommonResult.data(systemDictTypeService.listDictTypes());
    }

    @GetMapping("/export")
    @Operation(operationId = "8", summary = "导出字典类型")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = "system:dict_type:exportExcel")
    @ApiLog(value = "导出字典类型", recordResponseBody = false)
    public void exportExcel(HttpServletResponse response, @Valid QuerySystemDictTypeDTO querySystemDictTypeDTO) {
        systemDictTypeService.exportExcel(response, querySystemDictTypeDTO);
    }
}
