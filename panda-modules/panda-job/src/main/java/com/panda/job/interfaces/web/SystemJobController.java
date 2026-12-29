package com.panda.job.interfaces.web;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.panda.api.log.ApiLog;
import com.panda.common.entity.PageResult;
import com.panda.common.result.CommonResult;
import com.panda.job.application.dto.AddSystemJobDTO;
import com.panda.job.application.dto.QuerySystemJobDTO;
import com.panda.job.application.dto.QuerySystemJobLogDTO;
import com.panda.job.application.dto.UpdateSystemJobDTO;
import com.panda.job.application.vo.CronPreviewVO;
import com.panda.job.framework.SystemJobHandlerVO;
import com.panda.job.application.vo.SystemJobLogVO;
import com.panda.job.application.vo.SystemJobVO;
import com.panda.security.auth.StpSystem;
import com.panda.job.application.service.SystemJobLogService;
import com.panda.job.application.service.SystemJobService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "管理后台 - 定时任务管理")
@RestController
@Validated
@RequiredArgsConstructor
@RequestMapping("/system/job")
public class SystemJobController {

    private final SystemJobService systemJobService;
    private final SystemJobLogService systemJobLogService;

    @PostMapping("/page")
    @Operation(operationId = "querySystemJob", summary = "分页查询定时任务")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = "system:job:querySystemJob")
    @ApiLog(value = "查询定时任务列表", recordResponseBody = false)
    public CommonResult<PageResult<SystemJobVO>> pageJobs(@Valid @RequestBody QuerySystemJobDTO dto) {
        return CommonResult.data(systemJobService.pageJobs(dto));
    }

    @GetMapping("/{id}")
    @Operation(operationId = "findSystemJob", summary = "查询定时任务详情")
    @Parameter(name = "id", description = "任务ID", required = true)
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = "system:job:findSystemJob")
    @ApiLog("查询定时任务详情")
    public CommonResult<SystemJobVO> getJob(@PathVariable @Positive Long id) {
        return CommonResult.data(systemJobService.getJob(id));
    }

    @PostMapping
    @Operation(operationId = "addSystemJob", summary = "新增定时任务")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = "system:job:addSystemJob")
    @ApiLog("新增定时任务")
    public CommonResult<Boolean> createJob(@Valid @RequestBody AddSystemJobDTO dto) {
        return CommonResult.data(systemJobService.createJob(dto));
    }

    @PutMapping("/{id}")
    @Operation(operationId = "updateSystemJob", summary = "修改定时任务")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = "system:job:updateSystemJob")
    @ApiLog("修改定时任务")
    public CommonResult<Boolean> updateJob(@PathVariable @Positive Long id, @Valid @RequestBody UpdateSystemJobDTO dto) {
        return CommonResult.data(systemJobService.updateJob(id, dto));
    }

    @DeleteMapping("/{id}")
    @Operation(operationId = "deleteSystemJob", summary = "删除定时任务")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = "system:job:deleteSystemJob")
    @ApiLog("删除定时任务")
    public CommonResult<Boolean> deleteJob(@PathVariable @Positive Long id) {
        return CommonResult.data(systemJobService.deleteJob(id));
    }

    @PostMapping("/{id}/pause")
    @Operation(operationId = "pauseSystemJob", summary = "暂停定时任务")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = "system:job:pauseSystemJob")
    @ApiLog("暂停定时任务")
    public CommonResult<Boolean> pauseJob(@PathVariable @Positive Long id) {
        return CommonResult.data(systemJobService.pauseJob(id));
    }

    @PostMapping("/{id}/resume")
    @Operation(operationId = "resumeSystemJob", summary = "恢复定时任务")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = "system:job:resumeSystemJob")
    @ApiLog("恢复定时任务")
    public CommonResult<Boolean> resumeJob(@PathVariable @Positive Long id) {
        return CommonResult.data(systemJobService.resumeJob(id));
    }

    @PostMapping("/{id}/run")
    @Operation(operationId = "runSystemJob", summary = "立即执行定时任务")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = "system:job:runSystemJob")
    @ApiLog("立即执行定时任务")
    public CommonResult<Boolean> runJob(@PathVariable @Positive Long id) {
        return CommonResult.data(systemJobService.runJob(id));
    }

    @GetMapping("/handlers")
    @Operation(operationId = "listSystemJobHandlers", summary = "查询定时任务处理器")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = "system:job:querySystemJob")
    public CommonResult<List<SystemJobHandlerVO>> listHandlers() {
        return CommonResult.data(systemJobService.listHandlers());
    }

    @GetMapping("/cron/preview")
    @Operation(operationId = "previewSystemJobCron", summary = "预览 Cron 表达式未来触发时间")
    @Parameter(name = "cronExpression", description = "Cron 表达式", required = true)
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = "system:job:querySystemJob")
    public CommonResult<CronPreviewVO> previewCron(@RequestParam String cronExpression) {
        return CommonResult.data(systemJobService.previewCron(cronExpression));
    }

    @PostMapping("/log/page")
    @Operation(operationId = "querySystemJobLog", summary = "分页查询定时任务日志")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = "system:job:querySystemJobLog")
    @ApiLog(value = "查询定时任务日志", recordResponseBody = false)
    public CommonResult<PageResult<SystemJobLogVO>> pageJobLogs(@Valid @RequestBody QuerySystemJobLogDTO dto) {
        return CommonResult.data(systemJobLogService.pageJobLogs(dto));
    }

    @DeleteMapping("/log/clean")
    @Operation(operationId = "cleanSystemJobLog", summary = "清理定时任务日志")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = "system:job:cleanSystemJobLog")
    @ApiLog("清理定时任务日志")
    public CommonResult<Boolean> cleanJobLogs(@RequestParam @Positive Long jobId) {
        return CommonResult.data(systemJobLogService.cleanJobLogs(jobId));
    }
}