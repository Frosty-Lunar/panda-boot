package com.panda.system.infrastructure.persistence.mapper;

import com.mybatisflex.core.BaseMapper;
import com.mybatisflex.core.query.QueryWrapper;
import com.panda.system.infrastructure.persistence.dataobject.SystemUserUiPreferenceDO;
import org.apache.ibatis.annotations.Mapper;

import static com.panda.system.infrastructure.persistence.dataobject.table.SystemUserUiPreferenceDOTableDef.SYSTEM_USER_UI_PREFERENCE_DO;

@Mapper
public interface SystemUserUiPreferenceMapper extends BaseMapper<SystemUserUiPreferenceDO> {
    default SystemUserUiPreferenceDO findByUserId(Long userId) {
        if (userId == null) {
            return null;
        }
        return selectOneByQuery(QueryWrapper.create().where(SYSTEM_USER_UI_PREFERENCE_DO.USER_ID.eq(userId)));
    }

}
