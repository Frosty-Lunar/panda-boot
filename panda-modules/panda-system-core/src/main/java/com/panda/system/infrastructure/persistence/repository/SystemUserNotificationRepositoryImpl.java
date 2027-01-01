package com.panda.system.infrastructure.persistence.repository;

import com.panda.framework.repository.AbstractRepositoryImpl;
import com.panda.system.application.assembler.SystemUserNotificationAssembler;
import com.panda.system.domain.entity.SystemUserNotification;
import com.panda.system.domain.repository.SystemUserNotificationRepository;
import com.panda.system.infrastructure.persistence.dataobject.SystemUserNotificationDO;
import com.panda.system.infrastructure.persistence.mapper.SystemUserNotificationMapper;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.Collection;

/**
 * 用户通知仓储实现。
 */
@Repository
public class SystemUserNotificationRepositoryImpl
        extends AbstractRepositoryImpl<SystemUserNotification, SystemUserNotificationDO, SystemUserNotificationMapper>
        implements SystemUserNotificationRepository {

    public SystemUserNotificationRepositoryImpl(SystemUserNotificationMapper mapper) {
        super(mapper);
    }

    @Override
    protected SystemUserNotificationDO toDO(SystemUserNotification entity) {
        return SystemUserNotificationAssembler.INSTANCE.toDO(entity);
    }

    @Override
    protected SystemUserNotification toEntity(SystemUserNotificationDO dataObject) {
        return SystemUserNotificationAssembler.INSTANCE.toEntity(dataObject);
    }

    @Override
    public void deleteByUserIds(Collection<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return;
        }
        mapper.deleteByUserIds(new ArrayList<>(userIds));
    }

    @Override
    public void upsertReadStates(Collection<SystemUserNotification> states) {
        if (states == null || states.isEmpty()) {
            return;
        }
        mapper.upsertReadStates(states.stream().map(this::toDO).toList());
    }

    @Override
    public void upsertReceiptStates(Collection<SystemUserNotification> states) {
        if (states == null || states.isEmpty()) {
            return;
        }
        mapper.upsertReceiptStates(states.stream().map(this::toDO).toList());
    }

    @Override
    public void upsertRemovedStates(Collection<SystemUserNotification> states) {
        if (states == null || states.isEmpty()) {
            return;
        }
        mapper.upsertRemovedStates(states.stream().map(this::toDO).toList());
    }
}
