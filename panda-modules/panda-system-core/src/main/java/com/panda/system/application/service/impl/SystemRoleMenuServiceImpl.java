package com.panda.system.application.service.impl;

import cn.hutool.core.collection.CollUtil;
import com.panda.system.domain.entity.SystemRoleMenu;
import com.panda.system.infrastructure.persistence.mapper.SystemRoleMenuMapper;
import com.panda.system.application.service.SystemRoleMenuService;
import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.spring.service.impl.ServiceImpl;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.Collections;
import java.util.Set;

import static com.panda.system.domain.entity.table.SystemRoleMenuTableDef.SYSTEM_ROLE_MENU;
import static com.panda.common.util.CollectionUtils.convertSet;

@Slf4j
@Service
public class SystemRoleMenuServiceImpl extends ServiceImpl<SystemRoleMenuMapper, SystemRoleMenu> implements SystemRoleMenuService {
    @Override
    public Set<Long> getMenuIdsByRoleIds(Set<Long> roleIds) {
        if (CollUtil.isEmpty(roleIds)) {
            return Collections.emptySet();
        }
        return convertSet(
                listAs(
                        QueryWrapper.create()
                                .select(SYSTEM_ROLE_MENU.MENU_ID)
                                .where(SYSTEM_ROLE_MENU.ROLE_ID.in(roleIds)),
                        Long.class
                )
        );
    }

    @Override
    public Boolean deleteByMenuId(Long menuId) {
        return remove(QueryWrapper.create().where(SYSTEM_ROLE_MENU.MENU_ID.eq(menuId)));
    }

    @Override
    public void deleteListByRoleId(Long roleId) {
        remove(SYSTEM_ROLE_MENU.ROLE_ID.eq(roleId));
    }

    @Override
    public void deleteListByRoleIds(Collection<Long> roleIds) {
        if (CollUtil.isEmpty(roleIds)) {
            return;
        }
        remove(SYSTEM_ROLE_MENU.ROLE_ID.in(roleIds));
    }
}
