package com.panda.system.interfaces.web;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.panda.api.log.ApiLog;
import com.panda.common.result.CommonResult;
import com.panda.system.domain.dto.menu.AddSystemMenuDTO;
import com.panda.system.domain.dto.menu.QuerySystemMenuDTO;
import com.panda.system.domain.dto.menu.UpdateSystemMenuDTO;
import com.panda.system.domain.vo.menu.FindSystemMenuVO;
import com.panda.system.domain.vo.menu.GetSystemMenuTreeVO;
import com.panda.system.domain.vo.menu.QuerySystemMenuVO;
import com.panda.security.auth.StpSystem;
import com.panda.system.application.service.SystemMenuService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@Validated
@Tag(name = "菜单管理")
@RequiredArgsConstructor
@RequestMapping("/system/menu")
public class SystemMenuController {
    private final SystemMenuService systemMenuService;

    @GetMapping("/getSystemMenuTree")
    @Operation(operationId = "1", summary = "构建当前登录用户的菜单树")
    @ApiLog(value = "获取用户菜单树", recordResponseBody = false)
    public CommonResult<List<GetSystemMenuTreeVO>> getSystemMenuTree() {
        return CommonResult.data(systemMenuService.getSystemMenuTree());
    }

    @GetMapping("/querySystemMenu")
    @Operation(operationId = "2", summary = "获取菜单列表")
    @SaCheckPermission(value = "system:menu:querySystemMenu", type = StpSystem.LOGIN_TYPE)
    @ApiLog(value = "查询菜单列表", recordResponseBody = false)
    public CommonResult<List<QuerySystemMenuVO>> querySystemMenu(QuerySystemMenuDTO querySystemMenuDTO) {
        return CommonResult.data(systemMenuService.querySystemMenu(querySystemMenuDTO));
    }

    @PostMapping("/addSystemMenu")
    @Operation(operationId = "3", summary = "新增菜单")
    @SaCheckPermission(value = "system:menu:addSystemMenu", type = StpSystem.LOGIN_TYPE)
    @ApiLog("新增菜单")
    public CommonResult<Boolean> addSystemMenu(@Validated @RequestBody AddSystemMenuDTO addSystemMenuDTO) {
        return CommonResult.data(systemMenuService.addSystemMenu(addSystemMenuDTO));
    }

    @PutMapping("/updateSystemMenu")
    @Operation(operationId = "4", summary = "编辑菜单")
    @SaCheckPermission(value = "system:menu:updateSystemMenu", type = StpSystem.LOGIN_TYPE)
    @ApiLog("编辑菜单")
    public CommonResult<Boolean> updateSystemMenu(@Validated @RequestBody UpdateSystemMenuDTO updateSystemMenuDTO) {
        return CommonResult.data(systemMenuService.updateSystemMenu(updateSystemMenuDTO));
    }

    @DeleteMapping("/deleteSystemMenu/{id}")
    @Operation(operationId = "5", summary = "删除菜单")
    @SaCheckPermission(value = "system:menu:deleteSystemMenu", type = StpSystem.LOGIN_TYPE)
    @ApiLog("删除菜单")
    public CommonResult<Boolean> deleteSystemMenu(@PathVariable @Positive Long id) {
        return CommonResult.data(systemMenuService.deleteSystemMenu(id));
    }

    @GetMapping("/findSystemMenu/{id}")
    @Operation(operationId = "6", summary = "查找菜单")
    @SaCheckPermission(value = "system:menu:findSystemMenu", type = StpSystem.LOGIN_TYPE)
    @ApiLog("查找菜单")
    public CommonResult<FindSystemMenuVO> findSystemMenu(@PathVariable @Positive Long id) {
        return CommonResult.data(systemMenuService.findSystemMenu(id));
    }
}
