package com.panda.system.application.service.notification;

import com.panda.system.domain.entity.SystemNotification;

/**
 * 通知发布提醒投递器。
 * <p>
 * 后台「发布提醒渠道」的多选项以容器中实际存在的实现为准：
 * 只有在注册了对应投递器时，该渠道才会出现在可选范围内并在发布时真正投递；
 * 未注册的渠道在保存阶段会被直接拒绝，避免出现「勾选了却没有任何效果」的配置。
 *
 * @author panda
 */
public interface NotificationReminderSender {

    /** 渠道码，与 {@code remind_channels} 中存储的值一一对应（如 INAPP/EMAIL/SMS）。 */
    String channel();

    /** 通知发布时投递一次提醒。 */
    void remind(SystemNotification notification);
}
