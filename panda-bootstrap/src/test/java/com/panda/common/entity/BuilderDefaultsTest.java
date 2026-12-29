package com.panda.common.entity;

import com.panda.system.domain.dto.permission.AssignRoleMenuDTO;
import com.panda.system.domain.dto.permission.AssignUserRoleDTO;
import com.panda.system.domain.dto.user.UpdateUserRolesDTO;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BuilderDefaultsTest {

    @Test
    void permissionBuildersUseEmptyCollectionsByDefault() {
        AssignRoleMenuDTO roleMenu = AssignRoleMenuDTO.builder().build();
        AssignUserRoleDTO userRole = AssignUserRoleDTO.builder().build();
        UpdateUserRolesDTO updateRoles = UpdateUserRolesDTO.builder().build();

        assertNotNull(roleMenu.getMenuIds());
        assertTrue(roleMenu.getMenuIds().isEmpty());
        assertNotNull(userRole.getRoleIds());
        assertTrue(userRole.getRoleIds().isEmpty());
        assertNotNull(updateRoles.getRoleIds());
        assertTrue(updateRoles.getRoleIds().isEmpty());
    }
}
