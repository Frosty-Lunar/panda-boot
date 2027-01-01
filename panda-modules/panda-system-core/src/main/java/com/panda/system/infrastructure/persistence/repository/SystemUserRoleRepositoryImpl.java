package com.panda.system.infrastructure.persistence.repository;

import com.panda.framework.repository.AbstractRepositoryImpl;
import com.panda.system.application.assembler.SystemUserRoleAssembler;
import com.panda.system.domain.entity.SystemUserRole;
import com.panda.system.domain.repository.SystemUserRoleRepository;
import com.panda.system.infrastructure.persistence.dataobject.SystemUserRoleDO;
import com.panda.system.infrastructure.persistence.mapper.SystemUserRoleMapper;
import com.mybatisflex.core.query.QueryWrapper;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

import static com.panda.system.infrastructure.persistence.dataobject.table.SystemUserRoleDOTableDef.SYSTEM_USER_ROLE_DO;

/**
 * 用户-角色关联仓储实现。
 */
@Repository
public class SystemUserRoleRepositoryImpl
        extends AbstractRepositoryImpl<SystemUserRole, SystemUserRoleDO, SystemUserRoleMapper>
        implements SystemUserRoleRepository {

    public SystemUserRoleRepositoryImpl(SystemUserRoleMapper mapper) {
        super(mapper);
    }

    @Override
    protected SystemUserRoleDO toDO(SystemUserRole entity) {
        return SystemUserRoleAssembler.INSTANCE.toDO(entity);
    }

    @Override
    protected SystemUserRole toEntity(SystemUserRoleDO dataObject) {
        return SystemUserRoleAssembler.INSTANCE.toEntity(dataObject);
    }

    @Override
    public List<SystemUserRole> listByUserId(Long userId) {
        return mapper.selectListByQuery(QueryWrapper.create()
                        .where(SYSTEM_USER_ROLE_DO.USER_ID.eq(userId)))
                .stream().map(this::toEntity).toList();
    }

    @Override
    public List<Long> listUserIdsByRoleIds(Collection<Long> roleIds) {
        return mapper.selectListByQuery(QueryWrapper.create()
                        .select(SYSTEM_USER_ROLE_DO.USER_ID)
                        .where(SYSTEM_USER_ROLE_DO.ROLE_ID.in(roleIds)))
                .stream().map(SystemUserRoleDO::getUserId).distinct().toList();
    }

    @Override
    public void deleteByRoleId(Long roleId) {
        mapper.deleteByQuery(QueryWrapper.create()
                .where(SYSTEM_USER_ROLE_DO.ROLE_ID.eq(roleId)));
    }

    @Override
    public void deleteByRoleIds(Collection<Long> roleIds) {
        if (roleIds == null || roleIds.isEmpty()) {
            return;
        }
        mapper.deleteByQuery(QueryWrapper.create()
                .where(SYSTEM_USER_ROLE_DO.ROLE_ID.in(roleIds)));
    }

    @Override
    public boolean deleteByUserIdAndRoleIds(Long userId, Collection<Long> roleIds) {
        if (roleIds == null || roleIds.isEmpty()) {
            return true;
        }
        return mapper.deleteByQuery(QueryWrapper.create()
                .where(SYSTEM_USER_ROLE_DO.USER_ID.eq(userId)
                        .and(SYSTEM_USER_ROLE_DO.ROLE_ID.in(roleIds)))) > 0;
    }

    @Override
    public void deleteByUserId(Long userId) {
        mapper.deleteByQuery(QueryWrapper.create()
                .where(SYSTEM_USER_ROLE_DO.USER_ID.eq(userId)));
    }

    @Override
    public void deleteByUserIds(Collection<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return;
        }
        mapper.deleteByQuery(QueryWrapper.create()
                .where(SYSTEM_USER_ROLE_DO.USER_ID.in(userIds)));
    }
}
