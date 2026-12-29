package com.panda.system.application.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.StrUtil;
import cn.idev.excel.exception.ExcelRuntimeException;
import com.panda.common.constant.CacheConstant;
import com.panda.system.application.service.cache.SystemBusinessCacheTypes;
import com.panda.common.constant.CommonConstant;
import com.panda.common.constant.CommonStatusEnum;
import com.panda.common.entity.PageResult;
import com.panda.common.enums.NotificationTargetType;
import com.panda.common.exception.BusinessException;
import com.panda.system.domain.dto.permission.AssignUserRoleDTO;
import com.panda.system.domain.dto.user.AddSystemUserDTO;
import com.panda.system.domain.dto.user.QuerySystemUserDTO;
import com.panda.system.domain.dto.user.ResetUserPasswordDTO;
import com.panda.system.domain.dto.user.UpdateSystemUserDTO;
import com.panda.system.domain.dto.user.UpdateUserRolesDTO;
import com.panda.system.domain.dto.user.UpdateUserStatusDTO;
import com.panda.system.domain.convert.SystemUsersConvert;
import com.panda.system.domain.entity.SystemRole;
import com.panda.system.domain.entity.SystemUsers;
import com.panda.system.domain.vo.user.ExportSystemUserVO;
import com.panda.system.domain.vo.user.QuerySystemUserVO;
import com.panda.system.domain.vo.user.SimpleSystemUserVO;
import com.panda.system.domain.vo.user.UserImportTemplateVO;
import com.panda.system.domain.vo.user.UserRoleSummaryVO;
import com.panda.system.infrastructure.persistence.mapper.SystemNotificationTargetMapper;
import com.panda.system.infrastructure.persistence.mapper.SystemUserNotificationMapper;
import com.panda.system.infrastructure.persistence.mapper.SystemUsersMapper;
import com.panda.security.auth.StpSystem;
import com.panda.system.application.service.SystemPermissionService;
import com.panda.system.application.service.SystemRoleService;
import com.panda.system.application.service.SystemCacheService;
import com.panda.system.application.service.SystemCacheInvalidationService;
import com.panda.system.application.service.SystemAccountSecurityService;
import com.panda.system.application.service.SystemUserRoleService;
import com.panda.system.application.service.SystemUsersService;
import com.panda.common.util.CollectionUtils;
import com.panda.common.util.ExcelUtils;
import com.panda.common.util.PasswordUtils;
import com.panda.common.util.ThrowUtil;
import com.panda.common.util.ValidationUtils;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.core.update.UpdateChain;
import com.mybatisflex.spring.service.impl.ServiceImpl;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.ConstraintViolationException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Locale;
import java.util.stream.Collectors;


import static com.panda.system.domain.entity.table.SystemRoleTableDef.SYSTEM_ROLE;
import static com.panda.system.domain.entity.table.SystemUserRoleTableDef.SYSTEM_USER_ROLE;
import static com.panda.system.domain.entity.table.SystemUsersTableDef.SYSTEM_USERS;

@Slf4j
@Service
@RequiredArgsConstructor
public class SystemUsersServiceImpl extends ServiceImpl<SystemUsersMapper, SystemUsers> implements SystemUsersService {
    private static final int DEFAULT_SIMPLE_USER_LIST_LIMIT = 100;
    private static final int MAX_SIMPLE_USER_LIST_LIMIT = 500;

    private final SystemUserRoleService systemUserRoleService;
    private final SystemPermissionService systemPermissionService;
    private final SystemRoleService systemRoleService;
    private final SystemCacheService systemCacheService;
    private final SystemCacheInvalidationService systemCacheInvalidationService;
    private final SystemNotificationTargetMapper systemNotificationTargetMapper;
    private final SystemUserNotificationMapper systemUserNotificationMapper;
    private final SystemAccountSecurityService accountSecurityService;
    private final SystemUserAdvancedQueryBuilder advancedQueryBuilder;

    @Override
    public PageResult<QuerySystemUserVO> pageUsers(QuerySystemUserDTO querySystemUserDTO) {
        var queryWrapper = buildUserQuery(querySystemUserDTO);
        Page<QuerySystemUserVO> page = pageAs(new Page<>(querySystemUserDTO.getPageNo(),
                querySystemUserDTO.getPageSize()), queryWrapper, QuerySystemUserVO.class);
        return PageResult.of(page.getRecords(), page.getTotalRow());
    }

    @Override
    public QuerySystemUserVO getUser(Long id) {
        validateUserExists(id);
        return getUserProfile(id);
    }

    @Override
    public QuerySystemUserVO getUserProfile(Long id) {
        return systemCacheService.getOrLoad(SystemBusinessCacheTypes.USER_INFO, String.valueOf(id),
                () -> getOneAs(QueryWrapper.create().where(SYSTEM_USERS.ID.eq(id)), QuerySystemUserVO.class),
                CacheConstant.CACHE_TTL_LONG
        );
    }

    @Override
    public Boolean createUser(AddSystemUserDTO addSystemUserDTO) {
        String mobile = StrUtil.trimToNull(addSystemUserDTO.getMobile());
        String email = StrUtil.trimToNull(addSystemUserDTO.getEmail());
        validateUser(null, addSystemUserDTO.getUsername(), mobile, email);
        SystemUsers systemUsers = SystemUsersConvert.INSTANCE.toEntity(addSystemUserDTO);
        systemUsers.setMobile(mobile);
        systemUsers.setEmail(email);
        systemUsers.setStatus(CommonStatusEnum.ENABLE.getStatus());
        systemUsers.setPassword(PasswordUtils.encode(addSystemUserDTO.getPassword()));
        systemUsers.setAvatar(StrUtil.blankToDefault(systemUsers.getAvatar(), CommonConstant.DEFAULT_AVATAR));
        try {
            return save(systemUsers);
        } catch (DuplicateKeyException e) {
            throw new BusinessException("用户账号、手机号或邮箱已存在！");
        }
    }

    private void removeNotificationReferences(List<Long> userIds) {
        systemNotificationTargetMapper.deleteByTargetTypeAndTargetIds(
                NotificationTargetType.USER.getCode(), userIds);
        systemUserNotificationMapper.deleteByUserIds(userIds);
    }

    private void evictUserCache(Long id) {
        systemCacheInvalidationService.invalidateUser(id);
    }

    @Override
    public Boolean updateUser(UpdateSystemUserDTO updateSystemUserDTO) {
        validateUserModifiable(updateSystemUserDTO.getId());
        String mobile = StrUtil.trimToNull(updateSystemUserDTO.getMobile());
        String email = StrUtil.trimToNull(updateSystemUserDTO.getEmail());
        validateUser(updateSystemUserDTO.getId(), updateSystemUserDTO.getUsername(), mobile, email);
        SystemUsers systemUsers = SystemUsersConvert.INSTANCE.toEntity(updateSystemUserDTO);
        systemUsers.setMobile(mobile);
        systemUsers.setEmail(email);
        boolean result;
        try {
            result = updateById(systemUsers);
        } catch (DuplicateKeyException e) {
            throw new BusinessException("用户账号、手机号或邮箱已存在！");
        }
        if (result) {
            evictUserCache(updateSystemUserDTO.getId());
        }
        return result;
    }

    @Override
    public Boolean updateSelfProfile(UpdateSystemUserDTO updateSystemUserDTO) {
        getRequiredUser(updateSystemUserDTO.getId());
        String mobile = StrUtil.trimToNull(updateSystemUserDTO.getMobile());
        String email = StrUtil.trimToNull(updateSystemUserDTO.getEmail());
        String contactAddress = StrUtil.trimToNull(updateSystemUserDTO.getContactAddress());
        String introduction = StrUtil.trimToNull(updateSystemUserDTO.getIntroduction());
        validateMobileUnique(updateSystemUserDTO.getId(), mobile);
        validateEmailUnique(updateSystemUserDTO.getId(), email);
        boolean result;
        try {
            result = updateSelfProfileFields(updateSystemUserDTO, mobile, email, contactAddress, introduction);
        } catch (DuplicateKeyException e) {
            throw new BusinessException("用户账号、手机号或邮箱已存在！");
        }
        if (result) {
            evictUserCache(updateSystemUserDTO.getId());
        }
        return result;
    }

    /**
     * Only fields present in the self-service request are updated. Address and introduction
     * deliberately retain an explicit null after trimming so a submitted blank value clears
     * the column, while an omitted field (for example during an avatar-only update) is preserved.
     */
    protected boolean updateSelfProfileFields(UpdateSystemUserDTO source, String mobile, String email,
                                               String contactAddress, String introduction) {
        return UpdateChain.of(getMapper())
                .set(SYSTEM_USERS.REAL_NAME, source.getRealName(), source.getRealName() != null)
                .set(SYSTEM_USERS.MOBILE, mobile, source.getMobile() != null)
                .set(SYSTEM_USERS.EMAIL, email, source.getEmail() != null)
                .set(SYSTEM_USERS.AVATAR, source.getAvatar(), source.getAvatar() != null)
                .set(SYSTEM_USERS.SEX, source.getSex(), source.getSex() != null)
                .set(SYSTEM_USERS.CONTACT_ADDRESS, contactAddress, source.getContactAddress() != null)
                .set(SYSTEM_USERS.INTRODUCTION, introduction, source.getIntroduction() != null)
                .where(SYSTEM_USERS.ID.eq(source.getId()))
                .update();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean deleteUser(Long id) {
        validateUserDeletable(id);
        boolean result = removeById(id);
        if (result) {
            systemUserRoleService.remove(SYSTEM_USER_ROLE.USER_ID.eq(id));
            removeNotificationReferences(List.of(id));
            evictUserCache(id);
            afterCommit(() -> kickoutUser(id, "用户已删除并踢出所有登录会话"));
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean deleteUsers(List<Long> ids) {
        List<Long> distinctIds = CollectionUtils.normalizeBatchIds(ids);
        List<SystemUsers> users = listByIds(distinctIds);
        ThrowUtil.throwIf(users.size() != distinctIds.size(), "部分用户不存在或已被删除");
        users.forEach(this::validateUserDeletable);
        boolean result = removeByIds(distinctIds);
        if (result) {
            systemUserRoleService.remove(SYSTEM_USER_ROLE.USER_ID.in(distinctIds));
            removeNotificationReferences(distinctIds);
            distinctIds.forEach(this::evictUserCache);
            afterCommit(() -> distinctIds.forEach(id -> kickoutUser(id, "用户已批量删除并踢出所有登录会话")));
        }
        return result;
    }

    @Override
    public void exportUsers(HttpServletResponse response, QuerySystemUserDTO querySystemUserDTO) {
        QueryWrapper exportQuery = buildUserQuery(querySystemUserDTO).limit(CommonConstant.MAX_EXPORT_ROWS);
        List<ExportSystemUserVO> exportSystemUserVOList = mapper.selectListWithRelationsByQueryAs(exportQuery, ExportSystemUserVO.class);
        try {
            ExcelUtils.write(response, "用户数据.xlsx", "用户数据", ExportSystemUserVO.class, exportSystemUserVOList);
        } catch (IOException e) {
            log.info("导出用户数据失败！", e);
            throw new BusinessException("导出用户数据失败！");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean resetUserPassword(Long id, ResetUserPasswordDTO resetUserPasswordDTO) {
        validateUserModifiable(id);
        boolean result = updateById(SystemUsers.builder().id(id)
                .password(PasswordUtils.encode(resetUserPasswordDTO.getPassword()))
                .build());
        if (result) {
            accountSecurityService.advanceVersion(id);
            afterCommit(() -> kickoutUser(id, "用户密码已重置并踢出所有登录会话"));
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean importUsers(MultipartFile file, Boolean updateSupport) {
        ThrowUtil.throwIf(file == null || file.isEmpty(), "导入文件不能为空！");
        final List<UserImportTemplateVO> importRows;
        try {
            importRows = ExcelUtils.read(file, UserImportTemplateVO.class, CommonConstant.MAX_IMPORT_ROWS);
        } catch (IOException | ExcelRuntimeException e) {
            log.info("导入用户数据失败！", e);
            throw new BusinessException("导入用户数据失败！");
        }
        if (CollUtil.isEmpty(importRows)) {
            throw new BusinessException("用户导入列表为空！");
        }
        ThrowUtil.throwIf(importRows.size() > CommonConstant.MAX_IMPORT_ROWS,
                "单次最多导入 " + CommonConstant.MAX_IMPORT_ROWS + " 条用户数据！");

        List<ImportUser> importUsers = importRows.stream().map(this::validateAndConvertImportUser).toList();
        validateUniqueImportIdentities(importUsers);

        Map<String, SystemUsers> existingUsersByUsername = loadExistingUsersByUsername(importUsers);
        validateImportedIdentitiesAgainstExistingUsers(importUsers, existingUsersByUsername);

        List<SystemUsers> usersToCreate = new ArrayList<>();
        List<SystemUsers> usersToUpdate = new ArrayList<>();
        List<Long> updatedUserIds = new ArrayList<>();
        for (ImportUser importUser : importUsers) {
            SystemUsers existingUser = existingUsersByUsername.get(normalizeIdentityKey(importUser.username()));
            if (existingUser == null) {
                usersToCreate.add(importUser.toNewEntity());
            } else if (Boolean.TRUE.equals(updateSupport)) {
                validateUserModifiable(existingUser);
                usersToUpdate.add(importUser.toUpdateEntity(existingUser.getId()));
                updatedUserIds.add(existingUser.getId());
            }
        }
        if (CollUtil.isNotEmpty(usersToCreate)) {
            ThrowUtil.throwIf(!saveBatch(usersToCreate), "批量新增用户失败！");
        }
        if (CollUtil.isNotEmpty(usersToUpdate)) {
            ThrowUtil.throwIf(!updateBatch(usersToUpdate), "批量更新用户失败！");
            systemCacheInvalidationService.invalidateUsers(updatedUserIds);
        }
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean updateUserStatus(Long id, UpdateUserStatusDTO updateUserStatusDTO) {
        validateUserModifiable(id);
        Integer status = updateUserStatusDTO.getStatus();
        validateUserStatus(status);
        boolean result = updateById(SystemUsers.builder().id(id).status(status).build());
        if (result) {
            accountSecurityService.advanceVersion(id);
            evictUserCache(id);
            if (CommonStatusEnum.DISABLE.getStatus().equals(status)) {
                afterCommit(() -> kickoutUser(id, "用户已被封禁并踢出所有登录会话"));
            }
        }
        return result;
    }

    @Override
    public List<SimpleSystemUserVO> listSimpleUsers(String keyword, Integer limit) {
        QueryWrapper eligibleUserQuery = QueryWrapper.create()
                .select(SYSTEM_USER_ROLE.USER_ID)
                .from(SYSTEM_USER_ROLE)
                .innerJoin(SYSTEM_ROLE).on(SYSTEM_USER_ROLE.ROLE_ID.eq(SYSTEM_ROLE.ID))
                .where(SYSTEM_ROLE.STATUS.eq(CommonStatusEnum.ENABLE.getStatus()));
        QueryWrapper queryWrapper = QueryWrapper.create()
                .select(SYSTEM_USERS.ID, SYSTEM_USERS.USERNAME, SYSTEM_USERS.REAL_NAME)
                .where(SYSTEM_USERS.STATUS.eq(CommonStatusEnum.ENABLE.getStatus()))
                .where(SYSTEM_USERS.ID.in(eligibleUserQuery))
                .where(SYSTEM_USERS.USERNAME.like(keyword).or(SYSTEM_USERS.REAL_NAME.like(keyword))
                        .when(StrUtil.isNotBlank(keyword)))
                .orderBy(SYSTEM_USERS.REAL_NAME, true)
                .orderBy(SYSTEM_USERS.USERNAME, true)
                .limit(resolveSimpleUserListLimit(limit));
        return SystemUsersConvert.INSTANCE.toSimpleVOList(list(queryWrapper));
    }

    @Override
    public List<UserRoleSummaryVO> getUserRoleList(Long id) {
        validateUserExists(id);
        return CollectionUtils.convertList(systemRoleService.getSystemRolesByUserId(id), role -> UserRoleSummaryVO.builder()
                .id(role.getId())
                .name(role.getName())
                .code(role.getCode())
                .status(role.getStatus())
                .build());
    }

    @Override
    public Boolean updateUserRoles(Long id, UpdateUserRolesDTO updateUserRolesDTO) {
        validateUserModifiable(id);
        validateRoleIds(updateUserRolesDTO.getRoleIds());
        return systemPermissionService.assignUserRole(AssignUserRoleDTO.builder()
                .userId(id)
                .roleIds(updateUserRolesDTO.getRoleIds())
                .build());
    }

    void afterCommit(Runnable task) {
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

    private void kickoutUser(Long id, String message) {
        try { StpSystem.getStpLogic().kickout(id); } catch (Exception ignored) {}
        log.info("{}: userId={}", message, id);
    }

    private ImportUser validateAndConvertImportUser(UserImportTemplateVO importUser) {
        String mobile = StrUtil.trimToNull(importUser.getMobile());
        String email = StrUtil.trimToNull(importUser.getEmail());
        try {
            AddSystemUserDTO dto = SystemUsersConvert.INSTANCE.toAddDTO(importUser);
            dto.setMobile(mobile);
            dto.setEmail(email);
            dto.setPassword(importUser.getUsername() + "@12345678");
            ValidationUtils.validate(dto);
        } catch (ConstraintViolationException ex) {
            log.info("用户导入列表字段不符合要求！", ex);
            throw new BusinessException(ex.getMessage());
        }
        return new ImportUser(importUser.getUsername(), importUser.getRealName(), mobile, email,
                importUser.getSex());
    }

    private void validateUniqueImportIdentities(List<ImportUser> importUsers) {
        validateNoDuplicateValues(importUsers.stream().map(ImportUser::username).toList(), "用户名");
        validateNoDuplicateValues(importUsers.stream().map(ImportUser::mobile).filter(StrUtil::isNotBlank).toList(), "手机号");
        validateNoDuplicateValues(importUsers.stream().map(ImportUser::email).filter(StrUtil::isNotBlank).toList(), "邮箱");
    }

    private void validateNoDuplicateValues(Collection<String> values, String fieldName) {
        Set<String> seen = new HashSet<>();
        boolean hasDuplicate = values.stream().map(this::normalizeIdentityKey).anyMatch(value -> !seen.add(value));
        ThrowUtil.throwIf(hasDuplicate, "导入文件中存在重复" + fieldName + "！");
    }

    private Map<String, SystemUsers> loadExistingUsersByUsername(List<ImportUser> importUsers) {
        Set<String> usernames = importUsers.stream().map(ImportUser::username).collect(Collectors.toSet());
        List<SystemUsers> users = list(QueryWrapper.create().where(SYSTEM_USERS.USERNAME.in(usernames)));
        return users.stream().collect(Collectors.toMap(user -> normalizeIdentityKey(user.getUsername()), user -> user));
    }

    private void validateImportedIdentitiesAgainstExistingUsers(List<ImportUser> importUsers,
                                                                 Map<String, SystemUsers> existingUsersByUsername) {
        Set<String> mobileValues = importUsers.stream().map(ImportUser::mobile)
                .filter(StrUtil::isNotBlank).collect(Collectors.toSet());
        Set<String> emailValues = importUsers.stream().map(ImportUser::email)
                .filter(StrUtil::isNotBlank).collect(Collectors.toSet());
        Map<String, Long> userIdsByMobile = loadUserIdsByIdentity(SYSTEM_USERS.MOBILE, mobileValues);
        Map<String, Long> userIdsByEmail = loadUserIdsByIdentity(SYSTEM_USERS.EMAIL, emailValues);
        for (ImportUser importUser : importUsers) {
            SystemUsers existingUser = existingUsersByUsername.get(normalizeIdentityKey(importUser.username()));
            Long existingUserId = existingUser == null ? null : existingUser.getId();
            validateImportedIdentityOwner(userIdsByMobile.get(normalizeIdentityKey(importUser.mobile())), existingUserId, "手机号");
            validateImportedIdentityOwner(userIdsByEmail.get(normalizeIdentityKey(importUser.email())), existingUserId, "邮箱");
        }
    }

    private Map<String, Long> loadUserIdsByIdentity(com.mybatisflex.core.query.QueryColumn column, Set<String> values) {
        if (CollUtil.isEmpty(values)) {
            return Map.of();
        }
        return list(QueryWrapper.create().select(SYSTEM_USERS.ID, column).where(column.in(values))).stream()
                .collect(Collectors.toMap(user -> normalizeIdentityKey(String.valueOf(readIdentityValue(user, column))), SystemUsers::getId));
    }

    private Object readIdentityValue(SystemUsers user, com.mybatisflex.core.query.QueryColumn column) {
        return column.equals(SYSTEM_USERS.MOBILE) ? user.getMobile() : user.getEmail();
    }

    private void validateImportedIdentityOwner(Long ownerId, Long currentUserId, String fieldName) {
        ThrowUtil.throwIf(ownerId != null && !ownerId.equals(currentUserId), fieldName + "已存在！");
    }

    private int resolveSimpleUserListLimit(Integer limit) {
        if (limit == null) {
            return DEFAULT_SIMPLE_USER_LIST_LIMIT;
        }
        return Math.min(Math.max(limit, 1), MAX_SIMPLE_USER_LIST_LIMIT);
    }

    private String normalizeIdentityKey(String value) {
        return value == null ? null : value.toLowerCase(Locale.ROOT);
    }

    private record ImportUser(String username, String realName, String mobile, String email, Integer sex) {
        private SystemUsers toNewEntity() {
            return SystemUsers.builder()
                    .username(username)
                    .realName(realName)
                    .mobile(mobile)
                    .email(email)
                    .sex(sex)
                    .status(CommonStatusEnum.ENABLE.getStatus())
                    .password(PasswordUtils.encode(username + "@12345678"))
                    .avatar(CommonConstant.DEFAULT_AVATAR)
                    .build();
        }

        private SystemUsers toUpdateEntity(Long id) {
            return SystemUsers.builder()
                    .id(id)
                    .username(username)
                    .realName(realName)
                    .mobile(mobile)
                    .email(email)
                    .sex(sex)
                    .build();
        }
    }

    private QueryWrapper buildUserQuery(QuerySystemUserDTO querySystemUserDTO) {
        var queryWrapper = QueryWrapper.create()
                .select(SYSTEM_USERS.ALL_COLUMNS)
                .from(SYSTEM_USERS)
                .where(SYSTEM_USERS.USERNAME.like(querySystemUserDTO.getUsername()).when(StrUtil.isNotBlank(querySystemUserDTO.getUsername())))
                .where(SYSTEM_USERS.REAL_NAME.like(querySystemUserDTO.getRealName()).when(StrUtil.isNotBlank(querySystemUserDTO.getRealName())))
                .where(SYSTEM_USERS.MOBILE.like(querySystemUserDTO.getMobile()).when(StrUtil.isNotBlank(querySystemUserDTO.getMobile())))
                .where(SYSTEM_USERS.STATUS.eq(querySystemUserDTO.getStatus()).when(ObjUtil.isNotEmpty(querySystemUserDTO.getStatus())))
                .where(SYSTEM_USERS.ID.in(QueryWrapper.create().select(SYSTEM_USER_ROLE.USER_ID).from(SYSTEM_USER_ROLE).where(SYSTEM_USER_ROLE.ROLE_ID.eq(querySystemUserDTO.getRoleId()))).when(ObjUtil.isNotEmpty(querySystemUserDTO.getRoleId())))
                .orderBy(SYSTEM_USERS.UPDATE_TIME, false);
        if (ObjUtil.isNotEmpty(querySystemUserDTO.getCreateTime())) {
            queryWrapper.where(SYSTEM_USERS.CREATE_TIME.between(querySystemUserDTO.getCreateTime()[0], querySystemUserDTO.getCreateTime()[1]));
        }
        return advancedQueryBuilder.apply(queryWrapper, querySystemUserDTO);
    }

    private void validateUser(Long id, String username, String mobile, String email) {
        validateUserExists(id);
        validateUsernameUnique(id, username);
        validateMobileUnique(id, mobile);
        validateEmailUnique(id, email);
    }

    private SystemUsers getRequiredUser(Long id) {
        ThrowUtil.throwIf(id == null, "用户不存在！");
        SystemUsers systemUsers = getById(id);
        ThrowUtil.throwIf(ObjUtil.isEmpty(systemUsers), "用户不存在！");
        return systemUsers;
    }

    private void validateUserExists(Long id) {
        if (id == null) {
            return;
        }
        getRequiredUser(id);
    }

    private void validateUserDeletable(Long id) {
        validateUserDeletable(getRequiredUser(id));
    }

    private void validateUserDeletable(SystemUsers systemUsers) {
        ThrowUtil.throwIf(StrUtil.equals(systemUsers.getUsername(), CommonConstant.SUPER_ADMIN_USERNAME), "超级管理员账号不能删除！");
    }

    private void validateUserModifiable(Long id) {
        validateUserModifiable(getRequiredUser(id));
    }

    private void validateUserModifiable(SystemUsers systemUsers) {
        ThrowUtil.throwIf(StrUtil.equals(systemUsers.getUsername(), CommonConstant.SUPER_ADMIN_USERNAME), "超级管理员账号不能修改！");
    }

    private void validateUserStatus(Integer status) {
        ThrowUtil.throwIf(!CommonStatusEnum.isEnable(status) && !CommonStatusEnum.isDisable(status), "用户状态非法！");
    }

    private void validateRoleIds(Set<Long> roleIds) {
        if (CollUtil.isEmpty(roleIds)) {
            return;
        }
        List<SystemRole> roles = systemRoleService.listByIds(roleIds);
        ThrowUtil.throwIf(roles.size() != roleIds.size(), "存在无效角色，无法分配！");
    }

    private void validateUsernameUnique(Long id, String username) {
        if (StrUtil.isBlank(username)) {
            return;
        }
        ThrowUtil.throwIf(exists(SYSTEM_USERS.USERNAME.eq(username).and(SYSTEM_USERS.ID.ne(id))), "用户名已存在！");
    }

    void validateMobileUnique(Long id, String mobile) {
        if (StrUtil.isBlank(mobile)) {
            return;
        }
        ThrowUtil.throwIf(exists(SYSTEM_USERS.MOBILE.eq(mobile).and(SYSTEM_USERS.ID.ne(id))), "手机号已存在！");
    }

    void validateEmailUnique(Long id, String email) {
        if (StrUtil.isBlank(email)) {
            return;
        }
        ThrowUtil.throwIf(exists(SYSTEM_USERS.EMAIL.eq(email).and(SYSTEM_USERS.ID.ne(id))), "邮箱已存在！");
    }
}
