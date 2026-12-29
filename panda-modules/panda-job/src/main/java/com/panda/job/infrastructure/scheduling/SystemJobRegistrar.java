package com.panda.job.infrastructure.scheduling;

import com.panda.job.application.service.SystemJobService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * 启动时按任务表启用状态同步调度：启用的任务注册进调度引擎，停用的不调度。
 * 是否调度完全由前端配置的任务状态决定，无全局开关。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SystemJobRegistrar implements ApplicationRunner {

    private final SystemJobService systemJobService;

    @Override
    public void run(ApplicationArguments args) {
        try {
            systemJobService.syncEnabledJobs();
        } catch (Exception e) {
            log.error("同步定时任务调度失败", e);
        }
    }
}
