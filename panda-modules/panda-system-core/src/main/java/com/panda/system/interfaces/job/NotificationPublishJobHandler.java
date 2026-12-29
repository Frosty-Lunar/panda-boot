package com.panda.system.interfaces.job;

import com.panda.job.framework.SystemJobHandler;
import com.panda.job.framework.SystemJobHandlerDefinition;
import com.panda.system.application.service.SystemNotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * 通知定时发布任务：每分钟扫描到达开始时间的定时公告自动发布推送，
 * 并扫描已过结束时间的已发布公告自动置为过期
 *
 * @author panda
 */
@Slf4j
@Component
@RequiredArgsConstructor
@SystemJobHandlerDefinition(
        group = "通知管理",
        name = "notificationPublishHandler",
        description = "每分钟扫描定时公告：到开始时间自动发布推送，过结束时间自动过期"
)
public class NotificationPublishJobHandler implements SystemJobHandler {

    private final SystemNotificationService systemNotificationService;

    @Override
    public void execute(long jobId, Map<String, Object> params) {
        int count = systemNotificationService.publishDueScheduledNotifications();
        log.info("公告状态流转任务执行完成，jobId={}，本次流转数量={}", jobId, count);
    }
}
