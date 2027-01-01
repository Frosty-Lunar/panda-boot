package com.panda.system.infrastructure.persistence.mapper;

import com.panda.system.infrastructure.persistence.dataobject.SystemNotificationTargetDO;
import com.mybatisflex.core.BaseMapper;
import com.mybatisflex.core.query.QueryWrapper;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

import static com.panda.system.infrastructure.persistence.dataobject.table.SystemNotificationTargetDOTableDef.SYSTEM_NOTIFICATION_TARGET_DO;

@Mapper
public interface SystemNotificationTargetMapper extends BaseMapper<SystemNotificationTargetDO> {

    default int deleteByNotificationId(Long notificationId) {
        if (notificationId == null) {
            return 0;
        }
        return deleteByQuery(QueryWrapper.create().where(SYSTEM_NOTIFICATION_TARGET_DO.NOTIFICATION_ID.eq(notificationId)));
    }

    default int deleteByNotificationIds(List<Long> notificationIds) {
        if (notificationIds == null || notificationIds.isEmpty()) {
            return 0;
        }
        return deleteByQuery(QueryWrapper.create().where(SYSTEM_NOTIFICATION_TARGET_DO.NOTIFICATION_ID.in(notificationIds)));
    }

    /** Multi-table delete remains XML because it is not a basic single-table BaseMapper operation. */
    int deleteByTargetTypeAndTargetIds(String targetType, List<Long> targetIds);

    default List<Long> selectTargetIds(Long notificationId) {
        if (notificationId == null) {
            return List.of();
        }
        return selectListByQueryAs(QueryWrapper.create()
                .select(SYSTEM_NOTIFICATION_TARGET_DO.TARGET_ID)
                .where(SYSTEM_NOTIFICATION_TARGET_DO.NOTIFICATION_ID.eq(notificationId)), Long.class);
    }

    default List<SystemNotificationTargetDO> selectByNotificationIds(List<Long> notificationIds) {
        if (notificationIds == null || notificationIds.isEmpty()) {
            return List.of();
        }
        return selectListByQuery(QueryWrapper.create()
                .where(SYSTEM_NOTIFICATION_TARGET_DO.NOTIFICATION_ID.in(notificationIds))
                .orderBy(SYSTEM_NOTIFICATION_TARGET_DO.NOTIFICATION_ID.asc(), SYSTEM_NOTIFICATION_TARGET_DO.TARGET_ID.asc()));
    }
}
