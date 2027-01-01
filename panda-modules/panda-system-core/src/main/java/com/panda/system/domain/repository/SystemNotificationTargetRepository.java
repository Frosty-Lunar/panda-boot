package com.panda.system.domain.repository;

import com.panda.framework.repository.Repository;
import com.panda.system.domain.entity.SystemNotificationTarget;

import java.util.Collection;
import java.util.List;

/**
 * 通知受众仓储契约。
 */
public interface SystemNotificationTargetRepository extends Repository<SystemNotificationTarget> {

    void deleteByNotificationId(Long notificationId);

    void deleteByNotificationIds(Collection<Long> notificationIds);

    void deleteByTargetTypeAndTargetIds(String targetType, Collection<Long> targetIds);

    List<Long> selectTargetIds(Long notificationId);

    List<SystemNotificationTarget> selectByNotificationIds(Collection<Long> notificationIds);
}
