package com.panda.system.interfaces.web.auth;

import com.panda.common.result.CommonResult;
import com.panda.security.auth.StpSystem;
import com.panda.system.domain.vo.view.TableColumnMeta;
import com.panda.system.domain.vo.view.ViewColumnAlign;
import com.panda.system.domain.vo.view.ViewColumnFieldType;
import com.panda.system.domain.vo.view.ViewDateFormat;
import com.panda.system.domain.vo.view.ViewNumberGrouping;
import com.panda.system.application.service.auth.TableColumnMetaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 页面视图设置面板的元数据：库表列类型默认值，以及字段类型 / 日期格式的合法取值。
 */
@Validated
@RestController
@RequiredArgsConstructor
@Tag(name = "管理端 - 页面视图元数据")
@RequestMapping("/system/view-columns")
public class SystemViewColumnMetaController {
    private final TableColumnMetaService service;

    @GetMapping("/{pageKey}")
    @Operation(operationId = "1", summary = "获得页面字段类型默认值")
    public CommonResult<List<TableColumnMeta>> list(@PathVariable String pageKey) {
        StpSystem.getLoginIdAsLong();
        return CommonResult.data(service.listByPageKey(pageKey));
    }

    @GetMapping("/field-types")
    @Operation(operationId = "2", summary = "获得字段类型与日期格式的合法取值")
    public CommonResult<ViewColumnOptions> options() {
        StpSystem.getLoginIdAsLong();
        return CommonResult.data(new ViewColumnOptions(
                ViewColumnFieldType.codes(),
                ViewDateFormat.codes(),
                ViewNumberGrouping.codes(),
                ViewColumnAlign.codes()));
    }

    /** 前端下拉选项的唯一来源，避免两端各写一份枚举导致漂移。 */
    public record ViewColumnOptions(
            List<String> fieldTypes,
            List<String> dateFormats,
            List<String> numberGroupings,
            List<String> aligns) {
    }
}
