package com.panda.system.infrastructure.persistence.repository;

import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.StrUtil;
import com.panda.framework.repository.AbstractRepositoryImpl;
import com.panda.system.application.assembler.SystemMenuAssembler;
import com.panda.system.domain.dto.menu.QuerySystemMenuDTO;
import com.panda.system.domain.entity.SystemMenu;
import com.panda.system.domain.repository.SystemMenuRepository;
import com.panda.system.infrastructure.persistence.dataobject.SystemMenuDO;
import com.panda.system.infrastructure.persistence.mapper.SystemMenuMapper;
import com.mybatisflex.core.query.QueryWrapper;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

import static com.panda.system.infrastructure.persistence.dataobject.table.SystemMenuDOTableDef.SYSTEM_MENU_DO;

/**
 * 系统菜单仓储实现。
 */
@Repository
public class SystemMenuRepositoryImpl
        extends AbstractRepositoryImpl<SystemMenu, SystemMenuDO, SystemMenuMapper>
        implements SystemMenuRepository {

    public SystemMenuRepositoryImpl(SystemMenuMapper mapper) {
        super(mapper);
    }

    @Override
    protected SystemMenuDO toDO(SystemMenu entity) {
        return SystemMenuAssembler.INSTANCE.toDO(entity);
    }

    @Override
    protected SystemMenu toEntity(SystemMenuDO dataObject) {
        return SystemMenuAssembler.INSTANCE.toEntity(dataObject);
    }

    @Override
    public List<SystemMenu> listByQuery(QuerySystemMenuDTO dto) {
        return mapper.selectListByQuery(QueryWrapper.create()
                        .where(SYSTEM_MENU_DO.NAME.like(dto.getName()).when(StrUtil.isNotBlank(dto.getName())))
                        .and(SYSTEM_MENU_DO.STATUS.eq(dto.getStatus()).when(ObjUtil.isNotEmpty(dto.getStatus())))
                        .orderBy(SYSTEM_MENU_DO.PARENT_ID, true)
                        .orderBy(SYSTEM_MENU_DO.SORT, true))
                .stream().map(this::toEntity).toList();
    }

    @Override
    public boolean existsByName(String name, Long excludeId) {
        return mapper.selectCountByQuery(QueryWrapper.create()
                .where(SYSTEM_MENU_DO.NAME.eq(name).and(SYSTEM_MENU_DO.ID.ne(excludeId)))) > 0;
    }

    @Override
    public boolean existsByComponentName(String componentName, Long excludeId) {
        return mapper.selectCountByQuery(QueryWrapper.create()
                .where(SYSTEM_MENU_DO.COMPONENT_NAME.eq(componentName).and(SYSTEM_MENU_DO.ID.ne(excludeId)))) > 0;
    }

    @Override
    public boolean existsById(Long id) {
        return mapper.selectCountByQuery(QueryWrapper.create()
                .where(SYSTEM_MENU_DO.ID.eq(id))) > 0;
    }

    @Override
    public boolean existsByParentId(Long parentId) {
        return mapper.selectCountByQuery(QueryWrapper.create()
                .where(SYSTEM_MENU_DO.PARENT_ID.eq(parentId))) > 0;
    }

    @Override
    public List<SystemMenu> listByIdsIn(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return mapper.selectListByQuery(QueryWrapper.create().where(SYSTEM_MENU_DO.ID.in(ids)))
                .stream().map(this::toEntity).toList();
    }

    @Override
    public long countEnabledByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0L;
        }
        return mapper.selectCountByQuery(QueryWrapper.create()
                .where(SYSTEM_MENU_DO.ID.in(ids).and(SYSTEM_MENU_DO.STATUS.eq(0))));
    }
}
