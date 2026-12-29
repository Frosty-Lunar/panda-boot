package com.panda.system.infrastructure.persistence.mapper;

import com.mybatisflex.core.BaseMapper;
import com.mybatisflex.core.query.QueryWrapper;
import com.panda.system.domain.entity.SystemUserUiPreference;
import org.apache.ibatis.annotations.Mapper;

import static com.panda.system.domain.entity.table.SystemUserUiPreferenceTableDef.SYSTEM_USER_UI_PREFERENCE;

@Mapper
public interface SystemUserUiPreferenceMapper extends BaseMapper<SystemUserUiPreference> {
    default SystemUserUiPreference findByUserId(Long userId) {
        if (userId == null) {
            return null;
        }
        return selectOneByQuery(QueryWrapper.create().where(SYSTEM_USER_UI_PREFERENCE.USER_ID.eq(userId)));
    }

}
