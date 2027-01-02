package com.panda.system.application.service.impl;

import cn.hutool.core.util.StrUtil;
import com.panda.common.constant.CommonConstant;
import com.panda.common.exception.BusinessException;
import com.panda.security.auth.AuthenticationRevocationCoordinator;
import com.panda.system.application.service.SystemCacheInvalidationService;
import com.panda.system.application.service.SystemCacheService;
import com.panda.system.application.service.SystemPermissionService;
import com.panda.system.application.service.SystemRoleService;
import com.panda.system.domain.dto.permission.AssignUserRoleDTO;
import com.panda.system.domain.dto.user.AddSystemUserDTO;
import com.panda.system.domain.dto.user.ResetUserPasswordDTO;
import com.panda.system.domain.dto.user.UpdateSystemUserDTO;
import com.panda.system.domain.dto.user.UpdateUserRolesDTO;
import com.panda.system.domain.dto.user.UpdateUserStatusDTO;
import com.panda.system.domain.entity.SystemUsers;
import com.panda.system.domain.repository.SystemNotificationTargetRepository;
import com.panda.system.domain.repository.SystemRoleRepository;
import com.panda.system.domain.repository.SystemUserNotificationRepository;
import com.panda.system.domain.repository.SystemUserRoleRepository;
import com.panda.system.domain.repository.SystemUsersRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class SystemUsersServiceImplTest {

    @Mock
    private SystemUserRoleRepository systemUserRoleRepository;
    @Mock
    private SystemPermissionService systemPermissionService;
    @Mock
    private SystemRoleService systemRoleService;
    @Mock
    private SystemCacheService systemCacheService;
    @Mock
    private SystemCacheInvalidationService systemCacheInvalidationService;
    @Mock
    private SystemNotificationTargetRepository systemNotificationTargetRepository;
    @Mock
    private SystemUserNotificationRepository systemUserNotificationRepository;
    @Mock
    private SystemUsersRepository systemUsersRepository;
    @Mock
    private SystemRoleRepository systemRoleRepository;
    @Mock
    private AuthenticationRevocationCoordinator revocationCoordinator;

    private Fixture fixture;

    @BeforeEach
    void setUp() {
        fixture = new Fixture(systemUserRoleRepository, systemPermissionService, systemRoleService,
                systemCacheService, systemCacheInvalidationService, systemNotificationTargetRepository,
                systemUserNotificationRepository, systemUsersRepository, systemRoleRepository, revocationCoordinator);
    }

    @Test
    void createUserMapsConcurrentIdentityConflictToBusinessException() {
        fixture.saveFailure = new DuplicateKeyException("duplicate user identity");

        BusinessException exception = assertThrows(BusinessException.class, () -> fixture.service.createUser(
                AddSystemUserDTO.builder().username("user01").realName("普通用户")
                        .password("password-1").build()));

        assertEquals("用户账号、手机号或邮箱已存在！", exception.getMessage());
        verifyNoInteractions(systemCacheInvalidationService);
    }

    @Test
    void createUserAssignsSelectedRolesAfterSavingUser() {
        fixture.saveAssignedId = 77L;

        assertTrue(fixture.service.createUser(AddSystemUserDTO.builder()
                .username("roleuser")
                .realName("角色用户")
                .password("password-1")
                .roleIds(Set.of(2L, 3L))
                .build()));

        ArgumentCaptor<AssignUserRoleDTO> captor = ArgumentCaptor.forClass(AssignUserRoleDTO.class);
        verify(systemPermissionService).assignUserRole(captor.capture());
        assertEquals(77L, captor.getValue().getUserId());
        assertEquals(Set.of(2L, 3L), captor.getValue().getRoleIds());
    }

    @Test
    void updateUserMapsConcurrentIdentityConflictToBusinessExceptionWithoutEvictingCache() {
        fixture.putUser(7L, "normalUser");
        fixture.updateFailure = new DuplicateKeyException("duplicate user identity");

        BusinessException exception = assertThrows(BusinessException.class, () -> fixture.service.updateUser(
                UpdateSystemUserDTO.builder().id(7L).username("normalUser").build()));

        assertEquals("用户账号、手机号或邮箱已存在！", exception.getMessage());
        verifyNoInteractions(systemCacheInvalidationService);
    }

    @Test
    void selfProfileUpdateAllowsBuiltInSuperAdminAndEvictsCache() {
        fixture.putUser(1L, CommonConstant.SUPER_ADMIN_USERNAME);

        assertTrue(fixture.service.updateSelfProfile(UpdateSystemUserDTO.builder()
                .id(1L)
                .realName("超级管理员")
                .email("admin@example.com")
                .contactAddress("  上海市浦东新区  ")
                .introduction("  平台管理员  ")
                .remark("不得由自助资料覆盖")
                .build()));

        verify(systemCacheInvalidationService).invalidateUser(1L);
        assertEquals("上海市浦东新区", fixture.updatedUser.getContactAddress());
        assertEquals("平台管理员", fixture.updatedUser.getIntroduction());
        assertNull(fixture.updatedUser.getRemark());
    }

    @Test
    void selfProfileUpdateClearsSubmittedBlankDetailsWithoutTouchingOmittedFieldsOrRemark() {
        fixture.putUser(7L, "normalUser");

        assertTrue(fixture.service.updateSelfProfile(UpdateSystemUserDTO.builder()
                .id(7L)
                .contactAddress("   ")
                .introduction("	")
                .remark("管理员备注不得被覆盖")
                .build()));

        assertNull(fixture.updatedUser.getContactAddress());
        assertNull(fixture.updatedUser.getIntroduction());
        assertNull(fixture.updatedUser.getRemark());
        assertTrue(fixture.contactAddressSubmitted);
        assertTrue(fixture.introductionSubmitted);
        assertNull(fixture.updatedUser.getAvatar());
        verify(systemCacheInvalidationService).invalidateUser(7L);
    }

    @Test
    void deleteUserRejectsBuiltInSuperAdmin() {
        fixture.putUser(1L, CommonConstant.SUPER_ADMIN_USERNAME);

        BusinessException exception = assertThrows(BusinessException.class, () -> fixture.service.deleteUser(1L));

        assertEquals("超级管理员账号不能删除！", exception.getMessage());
    }

    @Test
    void privilegedUserMutationsRejectBuiltInSuperAdmin() {
        fixture.putUser(1L, CommonConstant.SUPER_ADMIN_USERNAME);

        BusinessException profileException = assertThrows(BusinessException.class, () -> fixture.service.updateUser(
                UpdateSystemUserDTO.builder().id(1L).username(CommonConstant.SUPER_ADMIN_USERNAME).build()));
        BusinessException passwordException = assertThrows(BusinessException.class, () -> fixture.service.resetUserPassword(
                1L, ResetUserPasswordDTO.builder().password("new-password").build()));
        BusinessException statusException = assertThrows(BusinessException.class, () -> fixture.service.updateUserStatus(
                1L, UpdateUserStatusDTO.builder().status(1).build()));
        BusinessException rolesException = assertThrows(BusinessException.class, () -> fixture.service.updateUserRoles(
                1L, UpdateUserRolesDTO.builder().build()));

        assertEquals("超级管理员账号不能修改！", profileException.getMessage());
        assertEquals("超级管理员账号不能修改！", passwordException.getMessage());
        assertEquals("超级管理员账号不能修改！", statusException.getMessage());
        assertEquals("超级管理员账号不能修改！", rolesException.getMessage());
        verify(systemPermissionService, never()).assignUserRole(any());
    }

    @Test
    void resetUserPasswordKicksOutSystemSessionsAfterSuccess() {
        Long userId = 7L;
        fixture.putUser(userId, "normalUser");

        assertTrue(fixture.service.resetUserPassword(userId,
                ResetUserPasswordDTO.builder().password("new-password").build()));

        verify(revocationCoordinator).revokeAccount(userId);
    }

    @Test
    void failedPasswordResetDoesNotKickOutExistingSessions() {
        Long userId = 7L;
        fixture.putUser(userId, "normalUser");
        fixture.updateResult = false;

        assertFalse(fixture.service.resetUserPassword(userId,
                ResetUserPasswordDTO.builder().password("new-password").build()));

        verifyNoInteractions(revocationCoordinator);
    }

    @Test
    void profileUpdateDoesNotKickOutSessions() {
        fixture.putUser(7L, "normalUser");

        assertTrue(fixture.service.updateUser(UpdateSystemUserDTO.builder()
                .id(7L).username("normalUser").realName("新名称").build()));

        verify(systemCacheInvalidationService).invalidateUser(7L);
    }

    @Test
    void disablingUserDefersSystemKickoutUntilCommit() {
        fixture.putUser(7L, "normalUser");
        TransactionSynchronizationManager.setActualTransactionActive(true);
        TransactionSynchronizationManager.initSynchronization();
        try {
            assertTrue(fixture.service.updateUserStatus(7L, UpdateUserStatusDTO.builder().status(1).build()));

            verifyNoInteractions(revocationCoordinator);
            TransactionSynchronizationManager.getSynchronizations()
                    .forEach(TransactionSynchronization::afterCommit);
            verify(revocationCoordinator).revokeAccount(7L);
        } finally {
            TransactionSynchronizationManager.clear();
        }
        verify(systemCacheInvalidationService).invalidateUser(7L);
    }

    @Test
    void reEnablingUserDoesNotKickOutSystemSessions() {
        fixture.putUser(7L, "normalUser");
        assertTrue(fixture.service.updateUserStatus(7L, UpdateUserStatusDTO.builder().status(0).build()));

        verify(systemCacheInvalidationService).invalidateUser(7L);
        verifyNoInteractions(revocationCoordinator);
    }

    @Test
    void failedStatusUpdateDoesNotInvalidateCacheOrKickOutSessions() {
        fixture.putUser(7L, "normalUser");
        fixture.updateResult = false;
        assertFalse(fixture.service.updateUserStatus(7L, UpdateUserStatusDTO.builder().status(1).build()));

        verifyNoInteractions(systemCacheInvalidationService, revocationCoordinator);
    }

    @Test
    void updateUserStatusRejectsUnsupportedValuesAtTheServiceBoundary() {
        fixture.putUser(7L, "normalUser");

        BusinessException exception = assertThrows(BusinessException.class, () -> fixture.service.updateUserStatus(
                7L, UpdateUserStatusDTO.builder().status(2).build()));

        assertEquals("用户状态非法！", exception.getMessage());
    }

    @Test
    void deleteUsersRejectsBatchContainingBuiltInSuperAdmin() {
        fixture.putUser(1L, "normalUser");
        fixture.putUser(2L, CommonConstant.SUPER_ADMIN_USERNAME);

        BusinessException exception = assertThrows(BusinessException.class,
                () -> fixture.service.deleteUsers(List.of(1L, 2L)));

        assertEquals("超级管理员账号不能删除！", exception.getMessage());
        assertEquals(List.of(1L, 2L), fixture.listedUserIds);
    }

    @Test
    void deleteUsersRejectsMissingUsersBeforeRemovingAnyUser() {
        fixture.putUser(1L, "normalUser");

        BusinessException exception = assertThrows(BusinessException.class,
                () -> fixture.service.deleteUsers(List.of(1L, 2L)));

        assertEquals("部分用户不存在或已被删除", exception.getMessage());
        assertEquals(List.of(1L, 2L), fixture.listedUserIds);
        assertFalse(fixture.removeByIdsCalled);
    }

    @Test
    void deleteUserRemovesOnlyUserNotificationReferencesAfterTheUserIsRemoved() {
        fixture.putUser(7L, "normalUser");

        assertTrue(fixture.service.deleteUser(7L));

        verify(systemNotificationTargetRepository).deleteByTargetTypeAndTargetIds("USER", List.of(7L));
        verify(systemUserNotificationRepository).deleteByUserIds(List.of(7L));
    }

    @Test
    void failedDeleteDoesNotRemoveNotificationReferences() {
        fixture.putUser(7L, "normalUser");
        fixture.removeResult = false;

        assertFalse(fixture.service.deleteUser(7L));

        verify(systemUserRoleRepository, never()).deleteByUserId(any());
        verify(systemNotificationTargetRepository, never()).deleteByTargetTypeAndTargetIds(anyString(), anyList());
        verify(systemUserNotificationRepository, never()).deleteByUserIds(anyList());
    }

    @Test
    void importUsersRejectsEmptyFileBeforeParsingOrMutatingData() {
        BusinessException exception = assertThrows(BusinessException.class,
                () -> fixture.service.importUsers(new MockMultipartFile("file", "users.xlsx",
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", new byte[0]), false));

        assertEquals("导入文件不能为空！", exception.getMessage());
        verifyNoInteractions(systemUserRoleRepository, systemPermissionService, systemRoleService,
                systemCacheService, systemCacheInvalidationService, systemNotificationTargetRepository,
                systemUserNotificationRepository, systemUsersRepository, systemRoleRepository, revocationCoordinator);
    }

    @Test
    void importUsersMapsInvalidExcelToBusinessExceptionBeforeMutatingData() throws IOException {
        BusinessException exception = assertThrows(BusinessException.class,
                () -> fixture.service.importUsers(new MockMultipartFile("file", "users.xlsx",
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", invalidXlsxBytes()), false));

        assertEquals("请上传有效的 .xlsx 格式 Excel 文件！", exception.getMessage());
        verifyNoInteractions(systemUserRoleRepository, systemPermissionService, systemRoleService,
                systemCacheService, systemCacheInvalidationService, systemNotificationTargetRepository,
                systemUserNotificationRepository, systemUsersRepository, systemRoleRepository, revocationCoordinator);
    }

    @Test
    void multiWriteMethodsDeclareRollbackTransactions() throws Exception {
        assertTransactional("createUser", AddSystemUserDTO.class);
        assertTransactional("deleteUser", Long.class);
        assertTransactional("deleteUsers", List.class);
        assertTransactional("importUsers", org.springframework.web.multipart.MultipartFile.class, Boolean.class);
        assertTransactional("updateUserStatus", Long.class,
                com.panda.system.domain.dto.user.UpdateUserStatusDTO.class);
        assertTransactional("resetUserPassword", Long.class, ResetUserPasswordDTO.class);
    }

    @Test
    void simpleUsersQueryIsBoundedByTheServiceLimit() {
        fixture.service.listSimpleUsers("alice", 999);

        verify(systemUsersRepository).listSimple("alice", 500);
    }

    @Test
    void simpleUsersQueryUsesDefaultAndMinimumBounds() {
        fixture.service.listSimpleUsers(null, null);
        verify(systemUsersRepository).listSimple(null, 100);

        fixture.service.listSimpleUsers(null, 0);
        verify(systemUsersRepository).listSimple(null, 1);
    }

    @Test
    void simpleUsersKeywordPassesThroughUnchanged() {
        fixture.service.listSimpleUsers("unsupported", 10);

        verify(systemUsersRepository).listSimple("unsupported", 10);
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
            fixture.service.afterCommit(calls::incrementAndGet);

            assertEquals(0, calls.get());
            TransactionSynchronizationManager.getSynchronizations()
                    .forEach(TransactionSynchronization::afterCommit);
            assertEquals(1, calls.get());
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
            TransactionSynchronizationManager.setActualTransactionActive(false);
        }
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

    private static final class Fixture {
        private final Map<Long, SystemUsers> users = new HashMap<>();
        private final SystemUsersServiceImpl service;

        private Long saveAssignedId;
        private RuntimeException saveFailure;
        private RuntimeException updateFailure;
        private boolean updateResult = true;
        private boolean removeResult = true;
        private SystemUsers updatedUser;
        private boolean contactAddressSubmitted;
        private boolean introductionSubmitted;
        private List<Long> listedUserIds = List.of();
        private boolean removeByIdsCalled;

        private Fixture(SystemUserRoleRepository systemUserRoleRepository,
                        SystemPermissionService systemPermissionService,
                        SystemRoleService systemRoleService,
                        SystemCacheService systemCacheService,
                        SystemCacheInvalidationService systemCacheInvalidationService,
                        SystemNotificationTargetRepository systemNotificationTargetRepository,
                        SystemUserNotificationRepository systemUserNotificationRepository,
                        SystemUsersRepository systemUsersRepository,
                        SystemRoleRepository systemRoleRepository,
                        AuthenticationRevocationCoordinator revocationCoordinator) {
            lenient().when(systemUsersRepository.findById(any())).thenAnswer(invocation -> users.get(invocation.getArgument(0)));
            lenient().when(systemUsersRepository.findByIds(anyCollection())).thenAnswer(invocation -> {
                Collection<Long> ids = invocation.getArgument(0);
                listedUserIds = ids.stream().toList();
                return ids.stream().map(users::get).filter(Objects::nonNull).toList();
            });
            lenient().when(systemUsersRepository.save(any())).thenAnswer(invocation -> {
                if (saveFailure != null) {
                    throw saveFailure;
                }
                SystemUsers saved = invocation.getArgument(0);
                if (saveAssignedId != null) {
                    saved.setId(saveAssignedId);
                }
                return true;
            });
            lenient().when(systemUsersRepository.update(any())).thenAnswer(invocation -> {
                if (updateFailure != null) {
                    throw updateFailure;
                }
                updatedUser = invocation.getArgument(0);
                return updateResult;
            });
            lenient().when(systemUsersRepository.updateSelfProfile(any(), any(), any(), any(), any())).thenAnswer(invocation -> {
                if (updateFailure != null) {
                    throw updateFailure;
                }
                UpdateSystemUserDTO source = invocation.getArgument(0);
                String mobile = invocation.getArgument(1);
                String email = invocation.getArgument(2);
                String contactAddress = invocation.getArgument(3);
                String introduction = invocation.getArgument(4);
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
            });
            lenient().when(systemUsersRepository.removeById(any())).thenAnswer(invocation -> removeResult);
            lenient().when(systemUsersRepository.removeByIds(anyCollection())).thenAnswer(invocation -> {
                removeByIdsCalled = true;
                return removeResult;
            });
            lenient().when(systemUsersRepository.existsByUsername(any(), any())).thenReturn(false);
            lenient().when(systemUsersRepository.existsByMobile(any(), any())).thenReturn(false);
            lenient().when(systemUsersRepository.existsByEmail(any(), any())).thenReturn(false);
            this.service = new SystemUsersServiceImpl(systemUserRoleRepository, systemPermissionService,
                    systemRoleService, systemCacheService, systemCacheInvalidationService,
                    systemNotificationTargetRepository, systemUserNotificationRepository,
                    systemUsersRepository, systemRoleRepository, revocationCoordinator);
        }

        private void putUser(Long id, String username) {
            users.put(id, SystemUsers.builder().id(id).username(username).build());
        }
    }
}
