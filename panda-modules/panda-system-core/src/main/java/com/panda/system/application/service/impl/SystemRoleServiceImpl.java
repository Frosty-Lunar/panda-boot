package com.panda.system.application.service.impl;

import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.StrUtil;
import com.panda.api.log.LogAuditApi;
import com.panda.common.constant.CacheConstant;
import com.panda.api.log.OperationLog;
import com.panda.system.application.service.cache.SystemBusinessCacheTypes;
import com.panda.common.constant.CommonStatusEnum;
import com.panda.common.constant.RoleConstants;
import com.panda.common.enums.NotificationTargetType;
import com.panda.common.entity.PageResult;
import com.panda.common.exception.BusinessException;
import com.panda.common.util.CollectionUtils;
import com.panda.system.application.assembler.SystemRoleAssembler;
import com.panda.system.domain.dto.role.AddSystemRoleDTO;
import com.panda.system.domain.dto.role.QuerySystemRoleDTO;
import com.panda.system.domain.dto.role.UpdateSystemRoleDTO;
import com.panda.system.domain.entity.SystemRole;
import com.panda.system.domain.repository.SystemRoleRepository;
import com.panda.system.domain.vo.role.*;
import com.panda.system.domain.repository.SystemNotificationTargetRepository;
import com.panda.system.application.service.SystemRoleMenuService;
import com.panda.system.application.service.SystemCacheService;
import com.panda.system.application.service.SystemCacheInvalidationService;
import com.panda.system.application.service.SystemRoleService;
import com.panda.system.application.service.SystemUserRoleService;
import com.panda.common.util.ExcelUtils;
import com.panda.common.util.ThrowUtil;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import com.panda.security.auth.AuthenticationRevocationCoordinator;

import java.io.IOException;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class SystemRoleServiceImpl implements SystemRoleService {
    private final SystemUserRoleService systemUserRoleService;
    private final SystemRoleMenuService systemRoleMenuService;
    private final SystemCacheService systemCacheService;
    private final SystemCacheInvalidationService systemCacheInvalidationService;
    private final SystemNotificationTargetRepository systemNotificationTargetRepository;
    private final LogAuditApi logAuditApi;
    private final SystemRoleRepository systemRoleRepository;
    private final AuthenticationRevocationCoordinator revocationCoordinator;

    @Override
    public List<SystemRoleVO> getSystemRolesByUserId(Long userId) {
        return systemCacheService.getOrLoad(SystemBusinessCacheTypes.USER_ROLES, String.valueOf(userId),
                () -> systemRoleRepository.listByUserId(userId).stream()
                        .map(SystemRoleAssembler.INSTANCE::toRoleVO)
                        .toList(),
                CacheConstant.CACHE_TTL_LONG
        );
    }

    @Override
    public boolean hasEnabledRole(Long userId) {
        return getSystemRolesByUserId(userId).stream()
                .anyMatch(role -> CommonStatusEnum.isEnable(role.getStatus()));
    }

    @Override
    public PageResult<QuerySystemRoleVO> querySystemRole(QuerySystemRoleDTO querySystemRoleDTO) {
        PageResult<SystemRole> page = systemRoleRepository.page(querySystemRoleDTO);
        List<QuerySystemRoleVO> records = page.getRecords().stream()
                .map(SystemRoleAssembler.INSTANCE::toQueryVO)
                .toList();
        return PageResult.of(records, page.getTotal());
    }

    @Override
    public FindSystemRoleVO findSystemRole(Long id) {
        return systemCacheService.getOrLoad(SystemBusinessCacheTypes.ROLE_INFO, String.valueOf(id),
                () -> SystemRoleAssembler.INSTANCE.toFindVO(systemRoleRepository.findById(id)),
                CacheConstant.CACHE_TTL_LONG
        );
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean updateSystemRole(UpdateSystemRoleDTO updateSystemRoleDTO) {
        SystemRole currentRole = validateRole(updateSystemRoleDTO.getId());
        validateRoleDuplicate(updateSystemRoleDTO.getName(), updateSystemRoleDTO.getCode(), currentRole.getId());
        SystemRole systemRole = SystemRoleAssembler.INSTANCE.toEntity(updateSystemRoleDTO);
        boolean result;
        try {
            result = systemRoleRepository.update(systemRole);
        } catch (DuplicateKeyException e) {
            throw new BusinessException("角色名称或标识已存在！");
        }
        if (result) {
            if ((systemRole.getStatus() != null && !systemRole.getStatus().equals(currentRole.getStatus()))
                    || (systemRole.getCode() != null && !systemRole.getCode().equals(currentRole.getCode()))) {
                afterCommit(() -> invalidateAccountsForRoles(List.of(systemRole.getId())));
            }
            systemCacheInvalidationService.invalidateRoleUpdated(updateSystemRoleDTO.getId());
            logAuditApi.operation("system_role", String.valueOf(systemRole.getId()), "UPDATE", Map.of());
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean addSystemRole(AddSystemRoleDTO addSystemRoleDTO) {
        validateRoleDuplicate(addSystemRoleDTO.getName(), addSystemRoleDTO.getCode(), null);
        SystemRole systemRole = SystemRoleAssembler.INSTANCE.toEntity(addSystemRoleDTO);
        systemRole.setStatus(ObjUtil.defaultIfNull(addSystemRoleDTO.getStatus(), CommonStatusEnum.ENABLE.getStatus()));
        systemRole.setType(ObjUtil.defaultIfNull(addSystemRoleDTO.getType(), RoleConstants.TYPE_CUSTOM));
        boolean result;
        try {
            result = systemRoleRepository.save(systemRole);
        } catch (DuplicateKeyException e) {
            throw new BusinessException("角色名称或标识已存在！");
        }
        if (result) {
            systemCacheInvalidationService.invalidateRoleCreated();
            logAuditApi.operation("system_role", String.valueOf(systemRole.getId()), "CREATE", Map.of());
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @OperationLog(businessType = "system_role", action = "DELETE", idArgument = 0)
    public Boolean deleteSystemRole(Long id) {
        validateRole(id);
        afterCommit(() -> invalidateAccountsForRoles(List.of(id)));
        boolean removed = systemRoleRepository.removeById(id);
        if (!removed) {
            throw new BusinessException("角色删除失败，请刷新后重试");
        }
        systemUserRoleService.deleteListByRoleId(id);
        systemNotificationTargetRepository.deleteByTargetTypeAndTargetIds(
                NotificationTargetType.ROLE.getCode(), List.of(id));
        systemRoleMenuService.deleteListByRoleId(id);
        systemCacheInvalidationService.invalidateRoleDeleted(id);
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean batchDeleteSystemRole(List<Long> ids) {
        List<Long> distinctIds = CollectionUtils.normalizeBatchIds(ids);
        List<SystemRole> roles = systemRoleRepository.findByIds(distinctIds);
        ThrowUtil.throwIf(roles.size() != distinctIds.size(), "部分角色不存在或已被删除！");
        roles.forEach(this::validateRole);
        afterCommit(() -> invalidateAccountsForRoles(distinctIds));
        boolean removed = systemRoleRepository.removeByIds(distinctIds);
        if (!removed) {
            throw new BusinessException("角色批量删除失败，请刷新后重试");
        }
        systemNotificationTargetRepository.deleteByTargetTypeAndTargetIds(
                NotificationTargetType.ROLE.getCode(), distinctIds);
        systemUserRoleService.deleteListByRoleIds(distinctIds);
        systemRoleMenuService.deleteListByRoleIds(distinctIds);
        systemCacheInvalidationService.invalidateRolesDeleted(distinctIds);
        distinctIds.forEach(id -> logAuditApi.operation("system_role", String.valueOf(id), "BATCH_DELETE",
                Map.of("batchSize", distinctIds.size())));
        return true;
    }

    @Override
    public void exportExcel(HttpServletResponse response, QuerySystemRoleDTO querySystemRoleDTO) {
        List<ExportSystemRoleVO> exportSystemRoleVOList = systemRoleRepository.listForExport(querySystemRoleDTO)
                .stream().map(SystemRoleAssembler.INSTANCE::toExportVO).toList();
        try {
            ExcelUtils.write(response, "角色数据.xlsx", "角色数据", ExportSystemRoleVO.class, exportSystemRoleVOList);
        } catch (IOException e) {
            log.info("导出角色数据失败！", e);
            throw new RuntimeException("导出角色数据失败！");
        }
    }

    @Override
    public List<GetAllSystemRoleVO> getAllSystemRole() {
        return systemCacheService.getOrLoad(SystemBusinessCacheTypes.ROLE_LIST_ENABLED, "all",
                () -> systemRoleRepository.listEnabledOrderedBySort().stream()
                        .map(SystemRoleAssembler.INSTANCE::toGetAllVO)
                        .toList(),
                CacheConstant.CACHE_TTL_LONG
        );
    }

    private SystemRole validateRole(Long id) {
        return validateRole(systemRoleRepository.findById(id));
    }

    private SystemRole validateRole(SystemRole systemRole) {
        ThrowUtil.throwIf(ObjUtil.isEmpty(systemRole), "该角色不存在！");
        ThrowUtil.throwIf(RoleConstants.isSystemRole(systemRole.getType()), "不能操作类型为系统内置的角色！");
        return systemRole;
    }

    private void validateRoleDuplicate(String name, String code, Long id) {
        // 0. 超级管理员，不允许创建
        ThrowUtil.throwIf(RoleConstants.isSuperAdmin(code), StrUtil.format("标识【{}】不能使用！", code));
        // 1. 角色名称是否重复
        ThrowUtil.throwIf(systemRoleRepository.existsByName(name, id), StrUtil.format("已经存在名为【{}】的角色！", name));
        // 2. 是否存在相同编码的角色
        if (StrUtil.isBlank(code)) {
            return;
        }
        ThrowUtil.throwIf(systemRoleRepository.existsByCode(code, id), StrUtil.format("已经存在标识为【{}】的角色！", code));
    }

    private void afterCommit(Runnable task) {
        if (TransactionSynchronizationManager.isActualTransactionActive()
                && TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    task.run();
                }
            });
            return;
        }
        task.run();
    }

    /** 角色状态或编码变更会影响持有该角色的全部账号权限，提交后踢出这些账号并通知各节点关闭连接。 */
    private void invalidateAccountsForRoles(List<Long> roleIds) {
        for (Long userId : systemUserRoleService.getUserIdsByRoleIds(roleIds)) {
            invalidateAccount(userId);
        }
    }

    private void invalidateAccount(Long userId) {
        try {
            revocationCoordinator.revokeAccount(userId);
        } catch (Exception exception) {
            log.warn("踢出登录会话失败: userId={}", userId, exception);
        }
    }
}
