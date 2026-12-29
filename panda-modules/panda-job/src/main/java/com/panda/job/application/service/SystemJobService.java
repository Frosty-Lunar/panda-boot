package com.panda.job.application.service;

import com.panda.common.entity.PageResult;
import com.panda.job.application.dto.AddSystemJobDTO;
import com.panda.job.application.dto.QuerySystemJobDTO;
import com.panda.job.application.dto.UpdateSystemJobDTO;
import com.panda.job.domain.entity.SystemJob;
import com.panda.job.application.vo.CronPreviewVO;
import com.panda.job.framework.SystemJobHandlerVO;
import com.panda.job.application.vo.SystemJobVO;
import com.mybatisflex.core.service.IService;

import java.util.List;

public interface SystemJobService extends IService<SystemJob> {

    /** 任务启用状态 */
    Integer STATUS_ENABLED = 0;

    /** 任务停用状态 */
    Integer STATUS_DISABLED = 1;

    /** 日志触发类型：计划调度 */
    int TRIGGER_TYPE_SCHEDULED = 0;

    /** 日志触发类型：手动立即执行 */
    int TRIGGER_TYPE_MANUAL = 1;

    Integer CONCURRENT_DISABLED = 0;
    Integer CONCURRENT_ENABLED = 1;
    Integer MISFIRE_FIRE_AND_PROCEED = 1;
    Integer MISFIRE_IGNORE_MISFIRES = 2;
    Integer MISFIRE_DO_NOTHING = 3;

    /**
     * 预览 Cron 表达式的未来触发时间（不落库、不注册调度）。
     */
    CronPreviewVO previewCron(String cronExpression);

    PageResult<SystemJobVO> pageJobs(QuerySystemJobDTO dto);

    SystemJobVO getJob(Long id);

    Boolean createJob(AddSystemJobDTO dto);

    Boolean updateJob(Long id, UpdateSystemJobDTO dto);

    Boolean deleteJob(Long id);

    Boolean pauseJob(Long id);

    Boolean resumeJob(Long id);

    Boolean runJob(Long id);

    /**
     * 执行管理员手动触发的任务，不受任务启停状态限制。
     */
    void executeJob(Long id);

    /**
     * 执行调度引擎触发的任务，仅执行仍处于启用状态的任务。
     */
    void executeScheduledJob(Long id);

    void syncEnabledJobs();

    List<SystemJobHandlerVO> listHandlers();
}