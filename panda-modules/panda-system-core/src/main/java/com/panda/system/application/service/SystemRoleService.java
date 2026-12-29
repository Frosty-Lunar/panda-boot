package com.panda.system.application.service;

import com.panda.common.entity.PageResult;
import com.panda.system.domain.dto.role.AddSystemRoleDTO;
import com.panda.system.domain.dto.role.QuerySystemRoleDTO;
import com.panda.system.domain.dto.role.UpdateSystemRoleDTO;
import com.panda.system.domain.entity.SystemRole;
import com.panda.system.domain.vo.role.FindSystemRoleVO;
import com.panda.system.domain.vo.role.GetAllSystemRoleVO;
import com.panda.system.domain.vo.role.QuerySystemRoleVO;
import com.panda.system.domain.vo.role.SystemRoleVO;
import com.mybatisflex.core.service.IService;
import jakarta.servlet.http.HttpServletResponse;

import java.util.List;

public interface SystemRoleService extends IService<SystemRole> {
    List<SystemRoleVO> getSystemRolesByUserId(Long userId);

    boolean hasEnabledRole(Long userId);

    PageResult<QuerySystemRoleVO> querySystemRole(QuerySystemRoleDTO querySystemRoleDTO);

    FindSystemRoleVO findSystemRole(Long id);

    Boolean updateSystemRole(UpdateSystemRoleDTO updateSystemRoleDTO);

    Boolean addSystemRole(AddSystemRoleDTO addSystemRoleDTO);

    Boolean deleteSystemRole(Long id);

    Boolean batchDeleteSystemRole(List<Long> ids);

    void exportExcel(HttpServletResponse response, QuerySystemRoleDTO querySystemRoleDTO);

    List<GetAllSystemRoleVO> getAllSystemRole();

}
