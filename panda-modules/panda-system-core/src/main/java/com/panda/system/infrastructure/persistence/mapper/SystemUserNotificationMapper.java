package com.panda.system.infrastructure.persistence.mapper;

import com.panda.system.infrastructure.persistence.dataobject.SystemUserNotificationDO;
import com.mybatisflex.core.BaseMapper;
import com.mybatisflex.core.query.QueryWrapper;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

import static com.panda.system.infrastructure.persistence.dataobject.table.SystemUserNotificationDOTableDef.SYSTEM_USER_NOTIFICATION_DO;

@Mapper
public interface SystemUserNotificationMapper extends BaseMapper<SystemUserNotificationDO> {

    default int deleteByUserIds(List<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return 0;
        }
        return deleteByQuery(QueryWrapper.create().where(SYSTEM_USER_NOTIFICATION_DO.USER_ID.in(userIds)));
    }

    /** Database-specific batch upsert remains XML. */
    int upsertReadStates(List<SystemUserNotificationDO> states);

    /** 回执确认：同时补齐 read_time 与 receipt_time，二者均取首次写入值。 */
    int upsertReceiptStates(List<SystemUserNotificationDO> states);

    /** Database-specific batch upsert remains XML. */
    int upsertRemovedStates(List<SystemUserNotificationDO> states);
}
