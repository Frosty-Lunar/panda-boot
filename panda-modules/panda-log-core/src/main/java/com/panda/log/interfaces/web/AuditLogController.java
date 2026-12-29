package com.panda.log.interfaces.web;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.panda.api.log.ApiLog;
import com.panda.api.log.AuditLogRecord;
import com.panda.common.entity.PageResult;
import com.panda.common.result.CommonResult;
import com.panda.log.api.AuditLogQuery;
import com.panda.log.application.monitor.AuditLogService;
import com.panda.log.application.monitor.dto.audit.AuditLogQueryDTO;
import com.panda.security.auth.StpSystem;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "审计日志")
@Validated
@RestController
@RequestMapping("/system/monitor/audit-log")
public class AuditLogController {
    private final AuditLogService service;

    public AuditLogController(AuditLogService service) {
        this.service = service;
    }

    @GetMapping("/page")
    @ApiLog(value = "分页查询审计日志", recordResponseBody = false)
    @SaCheckPermission(value = "monitor:auditLog:page", type = StpSystem.LOGIN_TYPE)
    public CommonResult<PageResult<AuditLogRecord>> page(@Valid AuditLogQueryDTO query) {
        var page = service.page(new AuditLogQuery(query.getPageNo(), query.getPageSize(), query.getType(),
                query.getBusinessType(), query.getBusinessId(), query.getTraceId(), query.getStartTime(), query.getEndTime()));
        return CommonResult.data(new PageResult<>(page.records(), page.total()));
    }

    @GetMapping("/detail/{id}")
    @ApiLog(value = "查询审计日志详情", recordResponseBody = false)
    @SaCheckPermission(value = "monitor:auditLog:detail", type = StpSystem.LOGIN_TYPE)
    public CommonResult<AuditLogRecord> detail(@PathVariable @Positive Long id) {
        return CommonResult.data(service.detail(id));
    }
}
