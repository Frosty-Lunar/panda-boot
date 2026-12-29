package com.panda.system.application.service.impl;

import com.panda.system.application.service.impl.SystemUsersServiceImpl;
import cn.dev33.satoken.stp.StpLogic;
import cn.hutool.core.util.StrUtil;
import com.panda.common.constant.CommonConstant;
import com.panda.security.auth.StpSystem;
import com.panda.common.exception.BusinessException;
import com.panda.system.domain.dto.user.AddSystemUserDTO;
import com.panda.system.domain.dto.user.ResetUserPasswordDTO;
import com.panda.system.domain.dto.user.UpdateSystemUserDTO;
import com.panda.system.domain.dto.user.UpdateUserRolesDTO;
import com.panda.system.domain.dto.user.UpdateUserStatusDTO;
import com.panda.system.domain.entity.SystemUsers;
import com.panda.system.infrastructure.persistence.mapper.SystemNotificationTargetMapper;
import com.panda.system.infrastructure.persistence.mapper.SystemUserNotificationMapper;
import com.panda.system.application.service.SystemCacheInvalidationService;
import com.panda.system.application.service.SystemCacheService;
import com.panda.system.application.service.SystemAccountSecurityService;
import com.panda.system.application.service.SystemPermissionService;
import com.panda.system.application.service.SystemRoleService;
import com.panda.system.application.service.SystemUserRoleService;
import com.mybatisflex.core.query.QueryCondition;
import com.mybatisflex.core.query.QueryWrapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.lang.reflect.Method;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.Serializable;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;


@ExtendWith(MockitoExtension.class)
class SystemUsersServiceImplTest {

    @Mock
    private SystemUserRoleService systemUserRoleService;
    @Mock
    private SystemPermissionService systemPermissionService;
    @Mock
    private SystemRoleService systemRoleService;
    @Mock
    private SystemCacheService systemCacheService;
    @Mock
    private SystemCacheInvalidationService systemCacheInvalidationService;
    @Mock
    private SystemNotificationTargetMapper systemNotificationTargetMapper;
    @Mock
    private SystemUserNotificationMapper systemUserNotificationMapper;

    @Mock
    private SystemAccountSecurityService accountSecurityService;

    @Mock

    private CapturingSystemUsersService service;

    @BeforeEach
    void setUp() {
        service = new CapturingSystemUsersService(
                systemUserRoleService,
                systemPermissionService,
                systemRoleService,
                systemCacheService,
                systemCacheInvalidationService,
                systemNotificationTargetMapper,
                systemUserNotificationMapper,
                accountSecurityService,
                new SystemUserAdvancedQueryBuilder()
        );
    }

    @Test
    void createUserMapsConcurrentIdentityConflictToBusinessException() {
        service.saveFailure = new DuplicateKeyException("duplicate user identity");

        BusinessException exception = assertThrows(BusinessException.class, () -> service.createUser(
                AddSystemUserDTO.builder().username("user01").realName("普通用户")
                        .password("password-1").build()));

        assertEquals("用户账号、手机号或邮箱已存在！", exception.getMessage());
        verifyNoInteractions(systemCacheInvalidationService);
    }

    @Test
    void updateUserMapsConcurrentIdentityConflictToBusinessExceptionWithoutEvictingCache() {
        service.putUser(7L, "normalUser");
        service.updateFailure = new DuplicateKeyException("duplicate user identity");

        BusinessException exception = assertThrows(BusinessException.class, () -> service.updateUser(
                UpdateSystemUserDTO.builder().id(7L).username("normalUser").build()));

        assertEquals("用户账号、手机号或邮箱已存在！", exception.getMessage());
        verifyNoInteractions(systemCacheInvalidationService);
    }

    @Test
    void selfProfileUpdateAllowsBuiltInSuperAdminAndEvictsCache() {
        service.putUser(1L, CommonConstant.SUPER_ADMIN_USERNAME);

        assertTrue(service.updateSelfProfile(UpdateSystemUserDTO.builder()
                .id(1L)
                .realName("超级管理员")
                .email("admin@example.com")
                .contactAddress("  上海市浦东新区  ")
                .introduction("  平台管理员  ")
                .remark("不得由自助资料覆盖")
                .build()));

        verify(systemCacheInvalidationService).invalidateUser(1L);
        assertEquals("上海市浦东新区", service.updatedUser.getContactAddress());
        assertEquals("平台管理员", service.updatedUser.getIntroduction());
        assertNull(service.updatedUser.getRemark());
    }

    @Test
    void selfProfileUpdateClearsSubmittedBlankDetailsWithoutTouchingOmittedFieldsOrRemark() {
        service.putUser(7L, "normalUser");

        assertTrue(service.updateSelfProfile(UpdateSystemUserDTO.builder()
                .id(7L)
                .contactAddress("   ")
                .introduction("	")
                .remark("管理员备注不得被覆盖")
                .build()));

        assertNull(service.updatedUser.getContactAddress());
        assertNull(service.updatedUser.getIntroduction());
        assertNull(service.updatedUser.getRemark());
        assertTrue(service.contactAddressSubmitted);
        assertTrue(service.introductionSubmitted);
        assertNull(service.updatedUser.getAvatar());
        verify(systemCacheInvalidationService).invalidateUser(7L);
    }

    @Test
    void deleteUserRejectsBuiltInSuperAdmin() {
        service.putUser(1L, CommonConstant.SUPER_ADMIN_USERNAME);

        BusinessException exception = assertThrows(BusinessException.class, () -> service.deleteUser(1L));

        assertEquals("超级管理员账号不能删除！", exception.getMessage());
    }

    @Test
    void privilegedUserMutationsRejectBuiltInSuperAdmin() {
        service.putUser(1L, CommonConstant.SUPER_ADMIN_USERNAME);

        BusinessException profileException = assertThrows(BusinessException.class, () -> service.updateUser(
                UpdateSystemUserDTO.builder().id(1L).username(CommonConstant.SUPER_ADMIN_USERNAME).build()));
        BusinessException passwordException = assertThrows(BusinessException.class, () -> service.resetUserPassword(
                1L, ResetUserPasswordDTO.builder().password("new-password").build()));
        BusinessException statusException = assertThrows(BusinessException.class, () -> service.updateUserStatus(
                1L, UpdateUserStatusDTO.builder().status(1).build()));
        BusinessException rolesException = assertThrows(BusinessException.class, () -> service.updateUserRoles(
                1L, UpdateUserRolesDTO.builder().build()));

        assertEquals("超级管理员账号不能修改！", profileException.getMessage());
        assertEquals("超级管理员账号不能修改！", passwordException.getMessage());
        assertEquals("超级管理员账号不能修改！", statusException.getMessage());
        assertEquals("超级管理员账号不能修改！", rolesException.getMessage());
        verify(systemPermissionService, never()).assignUserRole(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void resetUserPasswordAdvancesVersionAndKicksOutSystemSessionAfterSuccess() {
        Long userId = 7L;
        service.putUser(userId, "normalUser");
        StpLogic systemStpLogic = mock(StpLogic.class);

        try (MockedStatic<StpSystem> stpSystem = mockStatic(StpSystem.class)) {
            stpSystem.when(StpSystem::getStpLogic).thenReturn(systemStpLogic);

            assertTrue(service.resetUserPassword(userId,
                    ResetUserPasswordDTO.builder().password("new-password").build()));
        }

        verify(systemStpLogic).kickout(userId);
        verify(accountSecurityService).advanceVersion(userId);
        assertNull(service.updatedUser.getAuthVersion());
    }

    @Test
    void failedPasswordResetDoesNotKickOutExistingSessions() {
        Long userId = 7L;
        service.putUser(userId, "normalUser");
        service.updateResult = false;
        StpLogic systemStpLogic = mock(StpLogic.class);

        try (MockedStatic<StpSystem> stpSystem = mockStatic(StpSystem.class)) {
            stpSystem.when(StpSystem::getStpLogic).thenReturn(systemStpLogic);

            assertTrue(!service.resetUserPassword(userId,
                    ResetUserPasswordDTO.builder().password("new-password").build()));
        }

        verify(systemStpLogic, never()).kickout(userId);
        verifyNoInteractions(accountSecurityService);
    }

    @Test
    void profileUpdateDoesNotResetOrAdvanceTheDatabaseAuthenticationVersion() {
        service.putUser(7L, "normalUser");

        assertTrue(service.updateUser(UpdateSystemUserDTO.builder()
                .id(7L).username("normalUser").realName("新名称").build()));

        assertNull(service.updatedUser.getAuthVersion());
        verify(systemCacheInvalidationService).invalidateUser(7L);
        verifyNoInteractions(accountSecurityService);
    }

    @Test
    void disablingUserAdvancesVersionInTransactionAndDefersSystemKickoutUntilCommit() {
        service.putUser(7L, "normalUser");
        StpLogic systemStpLogic = mock(StpLogic.class);
        TransactionSynchronizationManager.setActualTransactionActive(true);
        TransactionSynchronizationManager.initSynchronization();
        try (MockedStatic<StpSystem> stpSystem = mockStatic(StpSystem.class)) {
            stpSystem.when(StpSystem::getStpLogic).thenReturn(systemStpLogic);

            assertTrue(service.updateUserStatus(7L, UpdateUserStatusDTO.builder().status(1).build()));

            verify(accountSecurityService).advanceVersion(7L);
            assertNull(service.updatedUser.getAuthVersion());
            verify(systemStpLogic, never()).kickout(7L);
            TransactionSynchronizationManager.getSynchronizations()
                    .forEach(TransactionSynchronization::afterCommit);
            verify(systemStpLogic).kickout(7L);
        } finally {
            TransactionSynchronizationManager.clear();
        }
        verify(systemCacheInvalidationService).invalidateUser(7L);
    }

    @Test
    void reEnablingUserAdvancesVersionWithoutKickingOutSystemSessions() {
        service.putUser(7L, "normalUser");
        StpLogic systemStpLogic = mock(StpLogic.class);
        try (MockedStatic<StpSystem> stpSystem = mockStatic(StpSystem.class)) {
            stpSystem.when(StpSystem::getStpLogic).thenReturn(systemStpLogic);

            assertTrue(service.updateUserStatus(7L, UpdateUserStatusDTO.builder().status(0).build()));
        }

        verify(accountSecurityService).advanceVersion(7L);
        verify(systemCacheInvalidationService).invalidateUser(7L);
        verifyNoInteractions(systemStpLogic);
        assertNull(service.updatedUser.getAuthVersion());
    }

    @Test
    void failedStatusUpdateDoesNotAdvanceVersionInvalidateCacheOrKickoutSessions() {
        service.putUser(7L, "normalUser");
        service.updateResult = false;
        StpLogic systemStpLogic = mock(StpLogic.class);
        try (MockedStatic<StpSystem> stpSystem = mockStatic(StpSystem.class)) {
            stpSystem.when(StpSystem::getStpLogic).thenReturn(systemStpLogic);

            assertFalse(service.updateUserStatus(7L, UpdateUserStatusDTO.builder().status(1).build()));
        }

        verifyNoInteractions(accountSecurityService, systemCacheInvalidationService, systemStpLogic);
    }

    @Test
    void updateUserStatusRejectsUnsupportedValuesAtTheServiceBoundary() {
        service.putUser(7L, "normalUser");

        BusinessException exception = assertThrows(BusinessException.class, () -> service.updateUserStatus(
                7L, UpdateUserStatusDTO.builder().status(2).build()));

        assertEquals("用户状态非法！", exception.getMessage());
    }

    @Test
    void deleteUsersRejectsBatchContainingBuiltInSuperAdmin() {
        service.putUser(1L, "normalUser");
        service.putUser(2L, CommonConstant.SUPER_ADMIN_USERNAME);

        BusinessException exception = assertThrows(BusinessException.class, () -> service.deleteUsers(List.of(1L, 2L)));

        assertEquals("超级管理员账号不能删除！", exception.getMessage());
        assertEquals(List.of(1L, 2L), service.listedUserIds);
    }

    @Test
    void deleteUsersRejectsMissingUsersBeforeRemovingAnyUser() {
        service.putUser(1L, "normalUser");

        BusinessException exception = assertThrows(BusinessException.class, () -> service.deleteUsers(List.of(1L, 2L)));

        assertEquals("部分用户不存在或已被删除", exception.getMessage());
        assertEquals(List.of(1L, 2L), service.listedUserIds);
        assertTrue(!service.removeByIdsCalled);
    }


    @Test
    void deleteUserRemovesOnlyUserNotificationReferencesAfterTheUserIsRemoved() {
        service.putUser(7L, "normalUser");

        assertTrue(service.deleteUser(7L));

        verify(systemNotificationTargetMapper).deleteByTargetTypeAndTargetIds("USER", List.of(7L));
        verify(systemUserNotificationMapper).deleteByUserIds(List.of(7L));
    }

    @Test
    void failedDeleteDoesNotRemoveNotificationReferences() {
        service.putUser(7L, "normalUser");
        service.removeResult = false;

        assertTrue(!service.deleteUser(7L));

        verify(systemUserRoleService, never()).remove(org.mockito.ArgumentMatchers.<com.mybatisflex.core.query.QueryCondition>any());
        verify(systemNotificationTargetMapper, never()).deleteByTargetTypeAndTargetIds(org.mockito.ArgumentMatchers.anyString(), anyList());
        verify(systemUserNotificationMapper, never()).deleteByUserIds(anyList());
    }

    @Test
    void importUsersRejectsEmptyFileBeforeParsingOrMutatingData() {
        BusinessException exception = assertThrows(BusinessException.class,
                () -> service.importUsers(new MockMultipartFile("file", "users.xlsx",
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", new byte[0]), false));

        assertEquals("导入文件不能为空！", exception.getMessage());
        verifyNoInteractions(systemUserRoleService, systemPermissionService, systemRoleService,
                systemCacheService, systemCacheInvalidationService, systemNotificationTargetMapper,
                systemUserNotificationMapper);
    }

    @Test
    void importUsersMapsInvalidExcelToBusinessExceptionBeforeMutatingData() throws IOException {
        BusinessException exception = assertThrows(BusinessException.class,
                () -> service.importUsers(new MockMultipartFile("file", "users.xlsx",
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", invalidXlsxBytes()), false));

        assertEquals("请上传有效的 .xlsx 格式 Excel 文件！", exception.getMessage());
        verifyNoInteractions(systemUserRoleService, systemPermissionService, systemRoleService,
                systemCacheService, systemCacheInvalidationService, systemNotificationTargetMapper,
                systemUserNotificationMapper);
    }

    @Test
    void multiWriteMethodsDeclareRollbackTransactions() throws Exception {
        assertTransactional("deleteUser", Long.class);
        assertTransactional("deleteUsers", List.class);
        assertTransactional("importUsers", org.springframework.web.multipart.MultipartFile.class, Boolean.class);
        assertTransactional("updateUserStatus", Long.class,
                com.panda.system.domain.dto.user.UpdateUserStatusDTO.class);
        assertTransactional("resetUserPassword", Long.class, ResetUserPasswordDTO.class);
    }

    @Test
    void simpleUsersQueryIncludesEnabledBackendAccountsWithEnabledRolesAndIsBounded() {
        service.listSimpleUsers("alice", 999);

        String sql = normalizeSql(service.lastListQuery.toSQL());
        assertTrue(sql.contains("select `id`, `username`, `real_name`"), sql);
        assertTrue(sql.contains("`status` = 0"), sql);
        assertTrue(sql.contains("`system_user_role`"), sql);
        assertTrue(sql.contains("`system_role`"), sql);
        assertFalse(sql.contains("platform_scope"), sql);
        assertTrue(sql.contains("`username` like '%alice%'"), sql);
        assertTrue(sql.contains("`real_name` like '%alice%'"), sql);
        assertTrue(sql.contains("limit 500"), sql);
    }

    @Test
    void simpleUsersQueryUsesDefaultAndMinimumBounds() {
        service.listSimpleUsers(null, null);
        assertTrue(normalizeSql(service.lastListQuery.toSQL()).contains("limit 100"));

        service.listSimpleUsers(null, 0);
        String sql = normalizeSql(service.lastListQuery.toSQL());
        assertFalse(sql.contains("platform_scope"), sql);
        assertTrue(sql.contains("limit 1"));
    }

    @Test
    void simpleUsersKeywordIsIndependentOfAnyLegacyDomainName() {
        service.listSimpleUsers("unsupported", 10);

        String sql = normalizeSql(service.lastListQuery.toSQL());
        assertTrue(sql.contains("`username` like '%unsupported%'"), sql);
        assertFalse(sql.contains("platform_scope"), sql);
        assertTrue(sql.contains("limit 10"), sql);
    }

    @Test
    void optionalIdentityNormalizationUsesHutoolStrUtil() {
        assertEquals("13800138000", StrUtil.trimToNull(" 13800138000 "));
        assertNull(StrUtil.trimToNull("   "));
        assertNull(StrUtil.trimToNull("\u00a0"));
        assertNull(StrUtil.trimToNull(null));
    }

    @Test
    void afterCommitDefersExternalSideEffectsUntilTransactionCommit() {
        AtomicInteger calls = new AtomicInteger();
        TransactionSynchronizationManager.initSynchronization();
        TransactionSynchronizationManager.setActualTransactionActive(true);
        try {
            service.afterCommit(calls::incrementAndGet);

            assertEquals(0, calls.get());
            TransactionSynchronizationManager.getSynchronizations()
                    .forEach(TransactionSynchronization::afterCommit);
            assertEquals(1, calls.get());
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
            TransactionSynchronizationManager.setActualTransactionActive(false);
        }
    }

    private static String normalizeSql(String sql) {
        return sql.replaceAll("\\s+", " ").toLowerCase();
    }

    private static byte[] invalidXlsxBytes() throws IOException {
        try (ByteArrayOutputStream output = new ByteArrayOutputStream();
             ZipOutputStream zip = new ZipOutputStream(output)) {
            zip.putNextEntry(new ZipEntry("[Content_Types].xml"));
            zip.write("<not-valid-xml".getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
            zip.finish();
            return output.toByteArray();
        }
    }

    private static void assertTransactional(String methodName, Class<?>... parameterTypes) throws Exception {
        Method method = SystemUsersServiceImpl.class.getMethod(methodName, parameterTypes);
        Transactional annotation = method.getAnnotation(Transactional.class);
        assertNotNull(annotation);
        assertEquals(Exception.class, annotation.rollbackFor()[0]);
    }

    private static final class CapturingSystemUsersService extends SystemUsersServiceImpl {
        private final Map<Serializable, SystemUsers> users = new HashMap<>();
        private QueryWrapper lastListQuery;
        private List<Long> listedUserIds = List.of();
        private boolean removeByIdsCalled;

        private boolean removeResult = true;
        private boolean updateResult = true;
        private RuntimeException saveFailure;
        private RuntimeException updateFailure;
        private SystemUsers updatedUser;
        private boolean contactAddressSubmitted;
        private boolean introductionSubmitted;

        private CapturingSystemUsersService(SystemUserRoleService systemUserRoleService,
                                            SystemPermissionService systemPermissionService,
                                            SystemRoleService systemRoleService,
                                            SystemCacheService systemCacheService,
                                            SystemCacheInvalidationService systemCacheInvalidationService,
                                            SystemNotificationTargetMapper systemNotificationTargetMapper,
                                            SystemUserNotificationMapper systemUserNotificationMapper,
                                            SystemAccountSecurityService accountSecurityService,
                                            SystemUserAdvancedQueryBuilder advancedQueryBuilder) {
            super(systemUserRoleService, systemPermissionService, systemRoleService, systemCacheService,
                    systemCacheInvalidationService, systemNotificationTargetMapper, systemUserNotificationMapper,
                    accountSecurityService, advancedQueryBuilder);
        }

        private void putUser(Long id, String username) {
            users.put(id, SystemUsers.builder().id(id).username(username).build());
        }

        @Override
        public SystemUsers getById(Serializable id) {
            return users.get(id);
        }

        @Override
        public boolean removeById(Serializable id) {
            return removeResult;
        }

        @Override
        public boolean updateById(SystemUsers entity) {
            if (updateFailure != null) {
                throw updateFailure;
            }
            updatedUser = entity;
            return updateResult;
        }

        @Override
        protected boolean updateSelfProfileFields(UpdateSystemUserDTO source, String mobile, String email,
                                                  String contactAddress, String introduction) {
            if (updateFailure != null) {
                throw updateFailure;
            }
            contactAddressSubmitted = source.getContactAddress() != null;
            introductionSubmitted = source.getIntroduction() != null;
            updatedUser = SystemUsers.builder()
                    .id(source.getId())
                    .realName(source.getRealName())
                    .mobile(mobile)
                    .email(email)
                    .avatar(source.getAvatar())
                    .sex(source.getSex())
                    .contactAddress(contactAddress)
                    .introduction(introduction)
                    .build();
            return updateResult;
        }

        @Override
        public boolean save(SystemUsers entity) {
            if (saveFailure != null) {
                throw saveFailure;
            }
            return true;
        }

        @Override
        public boolean exists(QueryCondition queryCondition) {
            return false;
        }

        @Override
        public List<SystemUsers> list(QueryWrapper queryWrapper) {
            lastListQuery = queryWrapper;
            return List.of();
        }

        @Override
        public List<SystemUsers> listByIds(Collection<? extends Serializable> ids) {
            listedUserIds = ids.stream().map(Long.class::cast).toList();
            return listedUserIds.stream().map(users::get).filter(java.util.Objects::nonNull).toList();
        }

        @Override
        public boolean removeByIds(Collection<? extends Serializable> ids) {
            removeByIdsCalled = true;
            return removeResult;
        }
    }
}
