package com.panda.system.infrastructure.persistence.repository;

import com.panda.framework.repository.AbstractRepositoryImpl;
import com.panda.system.application.assembler.SystemRoleMenuAssembler;
import com.panda.system.domain.entity.SystemRoleMenu;
import com.panda.system.domain.repository.SystemRoleMenuRepository;
import com.panda.system.infrastructure.persistence.dataobject.SystemRoleMenuDO;
import com.panda.system.infrastructure.persistence.mapper.SystemRoleMenuMapper;
import com.mybatisflex.core.query.QueryWrapper;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

import static com.panda.system.infrastructure.persistence.dataobject.table.SystemRoleMenuDOTableDef.SYSTEM_ROLE_MENU_DO;

/**
 * 角色-菜单关联仓储实现。
 */
@Repository
public class SystemRoleMenuRepositoryImpl
        extends AbstractRepositoryImpl<SystemRoleMenu, SystemRoleMenuDO, SystemRoleMenuMapper>
        implements SystemRoleMenuRepository {

    public SystemRoleMenuRepositoryImpl(SystemRoleMenuMapper mapper) {
        super(mapper);
    }

    @Override
    protected SystemRoleMenuDO toDO(SystemRoleMenu entity) {
        return SystemRoleMenuAssembler.INSTANCE.toDO(entity);
    }

    @Override
    protected SystemRoleMenu toEntity(SystemRoleMenuDO dataObject) {
        return SystemRoleMenuAssembler.INSTANCE.toEntity(dataObject);
    }

    @Override
    public List<Long> listMenuIdsByRoleIds(Collection<Long> roleIds) {
        if (roleIds == null || roleIds.isEmpty()) {
            return List.of();
        }
        return mapper.selectListByQueryAs(QueryWrapper.create()
                        .select(SYSTEM_ROLE_MENU_DO.MENU_ID)
                        .where(SYSTEM_ROLE_MENU_DO.ROLE_ID.in(roleIds)),
                Long.class);
    }

    @Override
    public boolean deleteByMenuId(Long menuId) {
        return mapper.deleteByQuery(QueryWrapper.create()
                .where(SYSTEM_ROLE_MENU_DO.MENU_ID.eq(menuId))) > 0;
    }

    @Override
    public void deleteByRoleId(Long roleId) {
        mapper.deleteByQuery(QueryWrapper.create()
                .where(SYSTEM_ROLE_MENU_DO.ROLE_ID.eq(roleId)));
    }

    @Override
    public void deleteByRoleIds(Collection<Long> roleIds) {
        if (roleIds == null || roleIds.isEmpty()) {
            return;
        }
        mapper.deleteByQuery(QueryWrapper.create()
                .where(SYSTEM_ROLE_MENU_DO.ROLE_ID.in(roleIds)));
    }

    @Override
    public boolean deleteByRoleIdAndMenuIds(Long roleId, Collection<Long> menuIds) {
        if (menuIds == null || menuIds.isEmpty()) {
            return true;
        }
        return mapper.deleteByQuery(QueryWrapper.create()
                .where(SYSTEM_ROLE_MENU_DO.ROLE_ID.eq(roleId)
                        .and(SYSTEM_ROLE_MENU_DO.MENU_ID.in(menuIds)))) > 0;
    }
}
