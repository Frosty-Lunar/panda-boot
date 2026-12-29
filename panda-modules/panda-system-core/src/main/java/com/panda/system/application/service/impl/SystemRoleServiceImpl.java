package com.panda.system.application.service.impl;

import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.StrUtil;
import com.panda.api.log.LogAuditApi;
import com.panda.common.constant.CacheConstant;
import com.panda.api.log.OperationLog;
import com.panda.system.application.service.cache.SystemBusinessCacheTypes;
import com.panda.common.constant.CommonConstant;
import com.panda.common.constant.CommonStatusEnum;
import com.panda.common.constant.RoleConstants;
import com.panda.common.enums.NotificationTargetType;
import com.panda.common.entity.PageResult;
import com.panda.common.exception.BusinessException;
import com.panda.framework.query.AdvancedQueryBuilder;
import com.panda.framework.query.AdvancedQueryBuilder.FieldSpec;
import com.panda.framework.query.AdvancedQueryBuilder.FieldType;
import com.panda.common.util.CollectionUtils;
import com.panda.system.domain.convert.SystemRoleConvert;
import com.panda.system.domain.dto.role.AddSystemRoleDTO;
import com.panda.system.domain.dto.role.QuerySystemRoleDTO;
import com.panda.system.domain.dto.role.UpdateSystemRoleDTO;
import com.panda.system.domain.entity.SystemRole;
import com.panda.system.domain.vo.role.*;
import com.panda.system.infrastructure.persistence.mapper.SystemNotificationTargetMapper;
import com.panda.system.infrastructure.persistence.mapper.SystemRoleMapper;
import com.panda.system.application.service.SystemRoleMenuService;
import com.panda.system.application.service.SystemCacheService;
import com.panda.system.application.service.SystemCacheInvalidationService;
import com.panda.system.application.service.SystemRoleService;
import com.panda.system.application.service.SystemUserRoleService;
import com.panda.common.util.ExcelUtils;
import com.panda.common.util.ThrowUtil;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.spring.service.impl.ServiceImpl;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.util.List;
import java.util.Map;

import static com.panda.system.domain.entity.table.SystemRoleTableDef.SYSTEM_ROLE;
import static com.panda.system.domain.entity.table.SystemUserRoleTableDef.SYSTEM_USER_ROLE;

@Slf4j
@Service
@RequiredArgsConstructor
public class SystemRoleServiceImpl extends ServiceImpl<SystemRoleMapper, SystemRole> implements SystemRoleService {
    /** 角色列表允许高级查询的字段白名单 */
    private static final Map<String, FieldSpec> ROLE_ADVANCED_FIELDS = Map.of(
            "name", new FieldSpec(SYSTEM_ROLE.NAME, FieldType.TEXT),
            "code", new FieldSpec(SYSTEM_ROLE.CODE, FieldType.TEXT),
            "remark", new FieldSpec(SYSTEM_ROLE.REMARK, FieldType.TEXT),
            "sort", new FieldSpec(SYSTEM_ROLE.SORT, FieldType.NUMBER),
            "type", new FieldSpec(SYSTEM_ROLE.TYPE, FieldType.NUMBER),
            "status", new FieldSpec(SYSTEM_ROLE.STATUS, FieldType.NUMBER),
            "createTime", new FieldSpec(SYSTEM_ROLE.CREATE_TIME, FieldType.DATETIME),
            "updateTime", new FieldSpec(SYSTEM_ROLE.UPDATE_TIME, FieldType.DATETIME)
    );

    private final SystemUserRoleService systemUserRoleService;
    private final SystemRoleMenuService systemRoleMenuService;
    private final SystemCacheService systemCacheService;
    private final SystemCacheInvalidationService systemCacheInvalidationService;
    private final SystemNotificationTargetMapper systemNotificationTargetMapper;
    private final LogAuditApi logAuditApi;
    private final com.panda.system.application.service.SystemAccountSecurityService accountSecurityService;

    @Override
    public List<SystemRoleVO> getSystemRolesByUserId(Long userId) {
        return systemCacheService.getOrLoad(SystemBusinessCacheTypes.USER_ROLES, String.valueOf(userId),
                () -> {
                    return listAs(buildUserRoleQuery(userId), SystemRoleVO.class);
                },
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
        var queryWrapper = QueryWrapper.create()
                .select(SYSTEM_ROLE.ALL_COLUMNS)
                .from(SYSTEM_ROLE)
                .where(SYSTEM_ROLE.NAME.like(querySystemRoleDTO.getName()).when(StrUtil.isNotEmpty(querySystemRoleDTO.getName())))
                .where(SYSTEM_ROLE.CODE.like(querySystemRoleDTO.getCode()).when(StrUtil.isNotEmpty(querySystemRoleDTO.getCode())))
                .where(SYSTEM_ROLE.STATUS.eq(querySystemRoleDTO.getStatus()).when(ObjUtil.isNotEmpty(querySystemRoleDTO.getStatus())))
                .orderBy(SYSTEM_ROLE.SORT, true);
        if (ObjUtil.isNotEmpty(querySystemRoleDTO.getCreateTime())) {
            queryWrapper.where(SYSTEM_ROLE.CREATE_TIME.between(querySystemRoleDTO.getCreateTime()[0], querySystemRoleDTO.getCreateTime()[1]));
        }
        AdvancedQueryBuilder.apply(queryWrapper, querySystemRoleDTO.getAdvancedQuery(), ROLE_ADVANCED_FIELDS);
        Page<QuerySystemRoleVO> page = pageAs(new Page<>(querySystemRoleDTO.getPageNo(),
                querySystemRoleDTO.getPageSize()), queryWrapper, QuerySystemRoleVO.class);
        return PageResult.of(page.getRecords(), page.getTotalRow());
    }

    @Override
    public FindSystemRoleVO findSystemRole(Long id) {
        return systemCacheService.getOrLoad(SystemBusinessCacheTypes.ROLE_INFO, String.valueOf(id),
                () -> getOneAs(QueryWrapper.create().where(SYSTEM_ROLE.ID.eq(id)), FindSystemRoleVO.class),
                CacheConstant.CACHE_TTL_LONG
        );
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean updateSystemRole(UpdateSystemRoleDTO updateSystemRoleDTO) {
        SystemRole currentRole = validateRole(updateSystemRoleDTO.getId());
        validateRoleDuplicate(updateSystemRoleDTO.getName(), updateSystemRoleDTO.getCode(), currentRole.getId());
        SystemRole systemRole = SystemRoleConvert.INSTANCE.toEntity(updateSystemRoleDTO);
        boolean result;
        try {
            result = updateById(systemRole);
        } catch (DuplicateKeyException e) {
            throw new BusinessException("角色名称或标识已存在！");
        }
        if (result) {
            if ((systemRole.getStatus() != null && !systemRole.getStatus().equals(currentRole.getStatus()))
                    || (systemRole.getCode() != null && !systemRole.getCode().equals(currentRole.getCode()))) {
                accountSecurityService.advanceVersionsForRoles(List.of(systemRole.getId()));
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
        SystemRole systemRole = SystemRoleConvert.INSTANCE.toEntity(addSystemRoleDTO);
        systemRole.setStatus(ObjUtil.defaultIfNull(addSystemRoleDTO.getStatus(), CommonStatusEnum.ENABLE.getStatus()));
        systemRole.setType(ObjUtil.defaultIfNull(addSystemRoleDTO.getType(), RoleConstants.TYPE_CUSTOM));
        boolean result;
        try {
            result = save(systemRole);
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
        accountSecurityService.advanceVersionsForRoles(List.of(id));
        boolean removed = removeById(id);
        if (!removed) {
            throw new BusinessException("角色删除失败，请刷新后重试");
        }
        systemUserRoleService.deleteListByRoleId(id);
        systemNotificationTargetMapper.deleteByTargetTypeAndTargetIds(
                NotificationTargetType.ROLE.getCode(), List.of(id));
        systemRoleMenuService.deleteListByRoleId(id);
        systemCacheInvalidationService.invalidateRoleDeleted(id);
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean batchDeleteSystemRole(List<Long> ids) {
        List<Long> distinctIds = CollectionUtils.normalizeBatchIds(ids);
        List<SystemRole> roles = listByIds(distinctIds);
        ThrowUtil.throwIf(roles.size() != distinctIds.size(), "部分角色不存在或已被删除！");
        roles.forEach(this::validateRole);
        accountSecurityService.advanceVersionsForRoles(distinctIds);
        boolean removed = removeByIds(distinctIds);
        if (!removed) {
            throw new BusinessException("角色批量删除失败，请刷新后重试");
        }
        systemNotificationTargetMapper.deleteByTargetTypeAndTargetIds(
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
        var queryWrapper = QueryWrapper.create()
                .select(SYSTEM_ROLE.ALL_COLUMNS)
                .from(SYSTEM_ROLE)
                .where(SYSTEM_ROLE.NAME.like(querySystemRoleDTO.getName()).when(StrUtil.isNotEmpty(querySystemRoleDTO.getName())))
                .where(SYSTEM_ROLE.CODE.like(querySystemRoleDTO.getCode()).when(StrUtil.isNotEmpty(querySystemRoleDTO.getCode())))
                .where(SYSTEM_ROLE.STATUS.eq(querySystemRoleDTO.getStatus()).when(ObjUtil.isNotEmpty(querySystemRoleDTO.getStatus())))
                .orderBy(SYSTEM_ROLE.SORT, true)
                .limit(CommonConstant.MAX_EXPORT_ROWS);
        if (ObjUtil.isNotEmpty(querySystemRoleDTO.getCreateTime())) {
            queryWrapper.where(SYSTEM_ROLE.CREATE_TIME.between(querySystemRoleDTO.getCreateTime()[0], querySystemRoleDTO.getCreateTime()[1]));
        }
        List<ExportSystemRoleVO> exportSystemRoleVOList = listAs(queryWrapper, ExportSystemRoleVO.class);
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
                () -> {
                    QueryWrapper queryWrapper = QueryWrapper.create()
                            .where(SYSTEM_ROLE.STATUS.eq(CommonStatusEnum.ENABLE.getStatus()))
                            .orderBy(SYSTEM_ROLE.SORT, true);
                    return listAs(queryWrapper, GetAllSystemRoleVO.class);
                },
                CacheConstant.CACHE_TTL_LONG
        );
    }

    private SystemRole validateRole(Long id) {
        return validateRole(getById(id));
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
        ThrowUtil.throwIf(exists(SYSTEM_ROLE.NAME.eq(name).and(SYSTEM_ROLE.ID.ne(id))), StrUtil.format("已经存在名为【{}】的角色！", name));
        // 2. 是否存在相同编码的角色
        if (StrUtil.isBlank(code)) {
            return;
        }
        ThrowUtil.throwIf(exists(SYSTEM_ROLE.CODE.eq(code).and(SYSTEM_ROLE.ID.ne(id))), StrUtil.format("已经存在标识为【{}】的角色！", code));
    }

    private QueryWrapper buildUserRoleQuery(Long userId) {
        return QueryWrapper.create()
                .select(SYSTEM_ROLE.ALL_COLUMNS)
                .from(SYSTEM_ROLE)
                .innerJoin(SYSTEM_USER_ROLE)
                .on(SYSTEM_USER_ROLE.ROLE_ID.eq(SYSTEM_ROLE.ID))
                .where(SYSTEM_USER_ROLE.USER_ID.eq(userId));
    }

}
