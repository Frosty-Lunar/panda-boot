package com.panda.system.interfaces.websocket.push;

import com.panda.system.domain.entity.SystemNotification;
import com.panda.system.application.service.notification.NotificationReminderSender;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

/**
 * 站内信发布提醒：通知发布后通过 WebSocket 实时推送给在线用户。
 * <p>
 * 使用 {@link ObjectProvider} 延迟获取处理器，避免与通知服务形成循环依赖。
 *
 * @author panda
 */
@Component
@RequiredArgsConstructor
public class InAppNotificationReminderSender implements NotificationReminderSender {

    private static final Logger log = LoggerFactory.getLogger(InAppNotificationReminderSender.class);

    private final ObjectProvider<NotificationWebSocketHandler> notificationWebSocketHandlerProvider;

    @Override
    public String channel() {
        return "INAPP";
    }

    @Override
    public void remind(SystemNotification notification) {
        NotificationWebSocketHandler handler = this.notificationWebSocketHandlerProvider.getIfAvailable();
        if (handler == null) {
            return;
        }
        try {
            handler.pushNotification(notification);
        } catch (Exception e) {
            log.warn("站内信提醒推送失败, notificationId={}", notification.getId(), e);
        }
    }
}
