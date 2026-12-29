package com.panda.system.infrastructure.persistence.mapper;

import com.panda.system.domain.entity.SystemUserNotification;
import com.mybatisflex.core.BaseMapper;
import com.mybatisflex.core.query.QueryWrapper;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

import static com.panda.system.domain.entity.table.SystemUserNotificationTableDef.SYSTEM_USER_NOTIFICATION;

@Mapper
public interface SystemUserNotificationMapper extends BaseMapper<SystemUserNotification> {

    default int deleteByUserIds(List<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return 0;
        }
        return deleteByQuery(QueryWrapper.create().where(SYSTEM_USER_NOTIFICATION.USER_ID.in(userIds)));
    }

    /** Database-specific batch upsert remains XML. */
    int upsertReadStates(List<SystemUserNotification> states);

    /** 回执确认：同时补齐 read_time 与 receipt_time，二者均取首次写入值。 */
    int upsertReceiptStates(List<SystemUserNotification> states);

    /** Database-specific batch upsert remains XML. */
    int upsertRemovedStates(List<SystemUserNotification> states);
}
