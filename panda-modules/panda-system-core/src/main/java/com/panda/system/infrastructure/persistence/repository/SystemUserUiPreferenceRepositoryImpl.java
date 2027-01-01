package com.panda.system.infrastructure.persistence.repository;

import com.panda.framework.repository.AbstractRepositoryImpl;
import com.panda.system.application.assembler.SystemUserUiPreferenceAssembler;
import com.panda.system.domain.entity.SystemUserUiPreference;
import com.panda.system.domain.repository.SystemUserUiPreferenceRepository;
import com.panda.system.infrastructure.persistence.dataobject.SystemUserUiPreferenceDO;
import com.panda.system.infrastructure.persistence.mapper.SystemUserUiPreferenceMapper;
import com.mybatisflex.core.query.QueryWrapper;
import org.springframework.stereotype.Repository;

import static com.panda.system.infrastructure.persistence.dataobject.table.SystemUserUiPreferenceDOTableDef.SYSTEM_USER_UI_PREFERENCE_DO;

/**
 * 用户界面偏好仓储实现。
 */
@Repository
public class SystemUserUiPreferenceRepositoryImpl
        extends AbstractRepositoryImpl<SystemUserUiPreference, SystemUserUiPreferenceDO, SystemUserUiPreferenceMapper>
        implements SystemUserUiPreferenceRepository {

    public SystemUserUiPreferenceRepositoryImpl(SystemUserUiPreferenceMapper mapper) {
        super(mapper);
    }

    @Override
    protected SystemUserUiPreferenceDO toDO(SystemUserUiPreference entity) {
        return SystemUserUiPreferenceAssembler.INSTANCE.toDO(entity);
    }

    @Override
    protected SystemUserUiPreference toEntity(SystemUserUiPreferenceDO dataObject) {
        return SystemUserUiPreferenceAssembler.INSTANCE.toEntity(dataObject);
    }

    @Override
    public SystemUserUiPreference findByUserId(Long userId) {
        SystemUserUiPreferenceDO dataObject = mapper.selectOneByQuery(QueryWrapper.create()
                .where(SYSTEM_USER_UI_PREFERENCE_DO.USER_ID.eq(userId)));
        return dataObject == null ? null : toEntity(dataObject);
    }
}
