package com.panda.system.application.service;

import com.panda.common.entity.PageResult;
import com.panda.system.domain.dto.user.AddSystemUserDTO;
import com.panda.system.domain.dto.user.QuerySystemUserDTO;
import com.panda.system.domain.dto.user.ResetUserPasswordDTO;
import com.panda.system.domain.dto.user.UpdateSystemUserDTO;
import com.panda.system.domain.dto.user.UpdateUserRolesDTO;
import com.panda.system.domain.dto.user.UpdateUserStatusDTO;
import com.panda.system.domain.entity.SystemUsers;
import com.panda.system.domain.vo.user.QuerySystemUserVO;
import com.panda.system.domain.vo.user.SimpleSystemUserVO;
import com.panda.system.domain.vo.user.UserRoleSummaryVO;
import com.mybatisflex.core.service.IService;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface SystemUsersService extends IService<SystemUsers> {
    PageResult<QuerySystemUserVO> pageUsers(QuerySystemUserDTO querySystemUserDTO);

    QuerySystemUserVO getUser(Long id);

    /**
     * 按 ID 读取用户资料（无存在性校验，未命中返回 null），供日志等非关键路径使用。
     */
    QuerySystemUserVO getUserProfile(Long id);

    Boolean createUser(AddSystemUserDTO addSystemUserDTO);

    Boolean updateUser(UpdateSystemUserDTO updateSystemUserDTO);

    /**
     * 更新当前登录用户可自行维护的资料，不允许修改用户名、状态、角色或密码。
     */
    Boolean updateSelfProfile(UpdateSystemUserDTO updateSystemUserDTO);

    Boolean deleteUser(Long id);

    Boolean deleteUsers(List<Long> ids);

    void exportUsers(HttpServletResponse response, QuerySystemUserDTO querySystemUserDTO);

    Boolean resetUserPassword(Long id, ResetUserPasswordDTO resetUserPasswordDTO);

    Boolean importUsers(MultipartFile file, Boolean updateSupport);

    Boolean updateUserStatus(Long id, UpdateUserStatusDTO updateUserStatusDTO);

    List<SimpleSystemUserVO> listSimpleUsers(String keyword, Integer limit);

    List<UserRoleSummaryVO> getUserRoleList(Long id);

    Boolean updateUserRoles(Long id, UpdateUserRolesDTO updateUserRolesDTO);
}
