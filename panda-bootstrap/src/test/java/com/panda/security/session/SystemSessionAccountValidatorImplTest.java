package com.panda.security.session;

import com.panda.system.infrastructure.security.session.SystemSessionAccountValidatorImpl;
import com.mybatisflex.core.query.QueryWrapper;
import com.panda.common.constant.CommonStatusEnum;
import com.panda.common.exception.BusinessException;
import com.panda.system.domain.entity.SystemUsers;
import com.panda.system.infrastructure.persistence.mapper.SystemRoleMapper;
import com.panda.system.infrastructure.persistence.mapper.SystemUsersMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SystemSessionAccountValidatorImplTest {

    @Mock
    private SystemUsersMapper usersMapper;
    @Mock
    private SystemRoleMapper roleMapper;

    private SystemSessionAccountValidatorImpl validator;

    @BeforeEach
    void setUp() {
        validator = new SystemSessionAccountValidatorImpl(usersMapper, roleMapper);
    }

    @Test
    void acceptsOnlyMatchingEnabledAccountWithAnEnabledBackendRole() {
        when(usersMapper.selectOneByQuery(any(QueryWrapper.class)))
                .thenReturn(account(CommonStatusEnum.ENABLE.getStatus(), 513L));
        when(roleMapper.selectCountByQuery(any(QueryWrapper.class))).thenReturn(1L);

        assertDoesNotThrow(() -> validator.validate(7L, 513L));

        var accountQuery = ArgumentCaptor.forClass(QueryWrapper.class);
        verify(usersMapper).selectOneByQuery(accountQuery.capture());
        String accountSql = accountQuery.getValue().toSQL();
        assertTrue(accountSql.contains("`auth_version`"), accountSql);
        assertTrue(accountSql.contains("`status`"), accountSql);
        assertTrue(accountSql.contains("`id` = 7"), accountSql);
        assertFalse(accountSql.contains("password"), accountSql);

        var rolesQuery = ArgumentCaptor.forClass(QueryWrapper.class);
        verify(roleMapper).selectCountByQuery(rolesQuery.capture());
        String rolesSql = rolesQuery.getValue().toSQL();
        assertTrue(rolesSql.contains("`system_user_role`"), rolesSql);
        assertTrue(rolesSql.contains("`user_id` = 7"), rolesSql);
        assertTrue(rolesSql.contains("`status` = " + CommonStatusEnum.ENABLE.getStatus()), rolesSql);
        assertFalse(rolesSql.contains("platform_scope"), rolesSql);
    }

    @Test
    void missingAccountIsRejectedWithoutLookingUpRoles() {
        assertRejectedBeforeRoleLookup(null);
    }

    @Test
    void disabledAccountIsRejectedWithoutLookingUpRoles() {
        assertRejectedBeforeRoleLookup(account(CommonStatusEnum.DISABLE.getStatus(), 9L));
    }

    @Test
    void missingAuthenticationVersionIsRejectedRatherThanDefaultedToZero() {
        assertRejectedBeforeRoleLookup(account(CommonStatusEnum.ENABLE.getStatus(), null));
    }

    @Test
    void changedAuthenticationVersionRejectsThePreviouslyIssuedSession() {
        assertRejectedBeforeRoleLookup(account(CommonStatusEnum.ENABLE.getStatus(), 10L));
    }

    @Test
    void matchingVersionDoesNotAllowAccountWithoutAnEnabledRole() {
        when(usersMapper.selectOneByQuery(any(QueryWrapper.class)))
                .thenReturn(account(CommonStatusEnum.ENABLE.getStatus(), 9L));
        when(roleMapper.selectCountByQuery(any(QueryWrapper.class))).thenReturn(0L);

        BusinessException exception = assertThrows(BusinessException.class, () -> validator.validate(7L, 9L));

        assertEquals(401, exception.getCode());
        assertEquals("账号没有可用角色，请重新登录", exception.getMessage());
    }

    @Test
    void everyValidationReadsANewDatabaseSnapshotRatherThanReusingAPreviousAcceptance() {
        when(usersMapper.selectOneByQuery(any(QueryWrapper.class)))
                .thenReturn(account(CommonStatusEnum.ENABLE.getStatus(), 9L),
                        account(CommonStatusEnum.ENABLE.getStatus(), 10L));
        when(roleMapper.selectCountByQuery(any(QueryWrapper.class))).thenReturn(1L);

        assertDoesNotThrow(() -> validator.validate(7L, 9L));
        BusinessException exception = assertThrows(BusinessException.class, () -> validator.validate(7L, 9L));

        assertEquals(401, exception.getCode());
        verify(usersMapper, times(2)).selectOneByQuery(any(QueryWrapper.class));
        verify(roleMapper, times(1)).selectCountByQuery(any(QueryWrapper.class));
    }

    @Test
    void validationStartsAnIndependentReadOnlyTransactionToAvoidCallerSnapshotAndFirstLevelCache() throws Exception {
        Transactional transaction = SystemSessionAccountValidatorImpl.class
                .getMethod("validate", long.class, long.class).getAnnotation(Transactional.class);

        assertNotNull(transaction);
        assertEquals(Propagation.REQUIRES_NEW, transaction.propagation());
        assertTrue(transaction.readOnly());
    }

    private void assertRejectedBeforeRoleLookup(SystemUsers account) {
        when(usersMapper.selectOneByQuery(any(QueryWrapper.class))).thenReturn(account);

        BusinessException exception = assertThrows(BusinessException.class, () -> validator.validate(7L, 9L));

        assertEquals(401, exception.getCode());
        assertEquals("登录状态已失效，请重新登录", exception.getMessage());
        verifyNoInteractions(roleMapper);
    }

    private static SystemUsers account(Integer status, Long authVersion) {
        return SystemUsers.builder().id(7L).status(status).authVersion(authVersion).build();
    }
}
