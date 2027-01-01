package com.panda.system.infrastructure.persistence.repository;

import com.panda.framework.repository.AbstractRepositoryImpl;
import com.panda.system.application.assembler.SystemNotificationTargetAssembler;
import com.panda.system.domain.entity.SystemNotificationTarget;
import com.panda.system.domain.repository.SystemNotificationTargetRepository;
import com.panda.system.infrastructure.persistence.dataobject.SystemNotificationTargetDO;
import com.panda.system.infrastructure.persistence.mapper.SystemNotificationTargetMapper;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * 通知受众仓储实现。
 */
@Repository
public class SystemNotificationTargetRepositoryImpl
        extends AbstractRepositoryImpl<SystemNotificationTarget, SystemNotificationTargetDO, SystemNotificationTargetMapper>
        implements SystemNotificationTargetRepository {

    public SystemNotificationTargetRepositoryImpl(SystemNotificationTargetMapper mapper) {
        super(mapper);
    }

    @Override
    protected SystemNotificationTargetDO toDO(SystemNotificationTarget entity) {
        return SystemNotificationTargetAssembler.INSTANCE.toDO(entity);
    }

    @Override
    protected SystemNotificationTarget toEntity(SystemNotificationTargetDO dataObject) {
        return SystemNotificationTargetAssembler.INSTANCE.toEntity(dataObject);
    }

    @Override
    public void deleteByNotificationId(Long notificationId) {
        mapper.deleteByNotificationId(notificationId);
    }

    @Override
    public void deleteByNotificationIds(Collection<Long> notificationIds) {
        if (notificationIds == null || notificationIds.isEmpty()) {
            return;
        }
        mapper.deleteByNotificationIds(new ArrayList<>(notificationIds));
    }

    @Override
    public void deleteByTargetTypeAndTargetIds(String targetType, Collection<Long> targetIds) {
        if (targetIds == null || targetIds.isEmpty()) {
            return;
        }
        mapper.deleteByTargetTypeAndTargetIds(targetType, new ArrayList<>(targetIds));
    }

    @Override
    public List<Long> selectTargetIds(Long notificationId) {
        return mapper.selectTargetIds(notificationId);
    }

    @Override
    public List<SystemNotificationTarget> selectByNotificationIds(Collection<Long> notificationIds) {
        if (notificationIds == null || notificationIds.isEmpty()) {
            return List.of();
        }
        return mapper.selectByNotificationIds(new ArrayList<>(notificationIds)).stream().map(this::toEntity).toList();
    }
}
