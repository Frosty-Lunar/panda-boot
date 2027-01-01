package com.panda.system.domain.repository;

import com.panda.common.entity.PageResult;
import com.panda.common.enums.NotificationChannel;
import com.panda.framework.repository.Repository;
import com.panda.system.domain.dto.notification.QuerySystemNotificationDTO;
import com.panda.system.domain.entity.SystemNotification;
import com.panda.system.domain.vo.notification.NotificationItemVO;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 系统通知仓储契约。
 */
public interface SystemNotificationRepository extends Repository<SystemNotification> {

    PageResult<SystemNotification> page(QuerySystemNotificationDTO query);

    List<SystemNotification> listDueScheduled(LocalDateTime now);

    List<SystemNotification> listExpired(LocalDateTime now);

    long countAudience(Long notificationId, boolean includeAll, boolean excludeAll);

    long countReceipts(Long notificationId);

    List<NotificationItemVO> selectChannelItems(Long userId, NotificationChannel channel, Boolean isRead, int limit);

    long countVisibleNotification(Long notificationId, Long userId);

    List<NotificationItemVO> selectVisibleItems(Long userId, Boolean isRead, String priority, String channel,
                                                Integer offset, Integer limit);

    long countVisibleItems(Long userId, Boolean isRead, String priority, String channel);

    List<Long> selectVisibleIds(Long userId, Boolean isRead, int limit);
}
