package com.panda.system.domain.repository;

import com.panda.framework.repository.Repository;
import com.panda.system.domain.entity.SystemUserNotification;

import java.util.Collection;

/**
 * 用户通知仓储契约。
 */
public interface SystemUserNotificationRepository extends Repository<SystemUserNotification> {

    void deleteByUserIds(Collection<Long> userIds);

    void upsertReadStates(Collection<SystemUserNotification> states);

    void upsertReceiptStates(Collection<SystemUserNotification> states);

    void upsertRemovedStates(Collection<SystemUserNotification> states);
}
