package com.panda.system.application.service.impl;

import com.panda.system.application.service.SystemRoleMenuService;
import com.panda.system.domain.repository.SystemRoleMenuRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.Set;

import static com.panda.common.util.CollectionUtils.convertSet;

@Slf4j
@Service
@RequiredArgsConstructor
public class SystemRoleMenuServiceImpl implements SystemRoleMenuService {

    private final SystemRoleMenuRepository systemRoleMenuRepository;

    @Override
    public Set<Long> getMenuIdsByRoleIds(Set<Long> roleIds) {
        return convertSet(systemRoleMenuRepository.listMenuIdsByRoleIds(roleIds));
    }

    @Override
    public Boolean deleteByMenuId(Long menuId) {
        return systemRoleMenuRepository.deleteByMenuId(menuId);
    }

    @Override
    public void deleteListByRoleId(Long roleId) {
        systemRoleMenuRepository.deleteByRoleId(roleId);
    }

    @Override
    public void deleteListByRoleIds(Collection<Long> roleIds) {
        systemRoleMenuRepository.deleteByRoleIds(roleIds);
    }
}
