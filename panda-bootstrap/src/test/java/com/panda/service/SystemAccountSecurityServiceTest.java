package com.panda.service;

import com.panda.system.application.service.SystemAccountSecurityService;
import com.mybatisflex.core.query.QueryCondition;
import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.core.update.UpdateChain;
import com.panda.common.exception.BusinessException;
import com.panda.system.domain.entity.SystemUsers;
import com.panda.system.infrastructure.persistence.mapper.SystemUsersMapper;
import com.panda.security.auth.SystemAccountAuthenticationChangedEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_SELF;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SystemAccountSecurityServiceTest {

    @Mock
    private SystemUsersMapper usersMapper;
    @Mock
    private ApplicationEventPublisher eventPublisher;

    private SystemAccountSecurityService service;

    @BeforeEach
    void setUp() {
        service = new SystemAccountSecurityService(usersMapper, eventPublisher);
    }

    @Test
    void incrementsDatabaseVersionAtomicallyAndPublishesTheVersionReadBackWithinTheTransaction() {
        UpdateChain<SystemUsers> update = updateChain();
        when(update.update()).thenReturn(true);
        when(usersMapper.selectOneByQuery(any(QueryWrapper.class)))
                .thenReturn(SystemUsers.builder().id(7L).authVersion(513L).build());

        try (MockedStatic<UpdateChain> chains = mockStatic(UpdateChain.class)) {
            chains.when(() -> UpdateChain.of(usersMapper)).thenReturn(update);
            service.advanceVersion(7L);
        }

        verify(update).setRaw("auth_version", "auth_version + 1");
        var predicate = ArgumentCaptor.forClass(QueryCondition.class);
        verify(update).where(predicate.capture());
        assertTrue(QueryWrapper.create().where(predicate.getValue()).toSQL().contains("`id` = 7"));
        var order = inOrder(update, usersMapper, eventPublisher);
        order.verify(update).update();
        order.verify(usersMapper).selectOneByQuery(any(QueryWrapper.class));
        order.verify(eventPublisher).publishEvent(new SystemAccountAuthenticationChangedEvent(7L, 513L));
    }

    @Test
    void nullAccountIdFailsBeforeCreatingAnUpdateOrPublishingAnEvent() {
        try (MockedStatic<UpdateChain> chains = mockStatic(UpdateChain.class)) {
            BusinessException exception = assertThrows(BusinessException.class, () -> service.advanceVersion(null));
            assertEquals("账号不存在，无法撤销认证资格", exception.getMessage());
            chains.verifyNoInteractions();
        }
        verifyNoInteractions(usersMapper, eventPublisher);
    }

    @Test
    void missingAccountFailsWithoutReadingAVersionOrPublishingAnEvent() {
        UpdateChain<SystemUsers> update = updateChain();
        when(update.update()).thenReturn(false);
        try (MockedStatic<UpdateChain> chains = mockStatic(UpdateChain.class)) {
            chains.when(() -> UpdateChain.of(usersMapper)).thenReturn(update);
            BusinessException exception = assertThrows(BusinessException.class, () -> service.advanceVersion(7L));
            assertEquals("账号不存在，无法撤销认证资格", exception.getMessage());
        }
        verifyNoInteractions(usersMapper, eventPublisher);
    }

    @Test
    void missingVersionReadBackFailsInsteadOfPublishingAnUnverifiableVersion() {
        UpdateChain<SystemUsers> update = updateChain();
        when(update.update()).thenReturn(true);
        when(usersMapper.selectOneByQuery(any(QueryWrapper.class)))
                .thenReturn(SystemUsers.builder().id(7L).build());
        try (MockedStatic<UpdateChain> chains = mockStatic(UpdateChain.class)) {
            chains.when(() -> UpdateChain.of(usersMapper)).thenReturn(update);
            BusinessException exception = assertThrows(BusinessException.class, () -> service.advanceVersion(7L));
            assertEquals("账号认证版本读取失败", exception.getMessage());
        }
        verifyNoInteractions(eventPublisher);
    }

    @Test
    void roleVersionInvalidationUpdatesAllAssignedAccountsInOneStatement() {
        UpdateChain<SystemUsers> update = updateChain();
        try (MockedStatic<UpdateChain> chains = mockStatic(UpdateChain.class)) {
            chains.when(() -> UpdateChain.of(usersMapper)).thenReturn(update);
            service.advanceVersionsForRoles(List.of(10L, 11L));
        }

        verify(update).setRaw("auth_version", "auth_version + 1");
        var predicate = ArgumentCaptor.forClass(QueryCondition.class);
        verify(update).where(predicate.capture());
        String sql = QueryWrapper.create().where(predicate.getValue()).toSQL();
        assertTrue(sql.contains("`system_user_role`"), sql);
        assertTrue(sql.contains("`role_id` IN (10, 11)"), sql);
        assertTrue(sql.contains("`user_id`"), sql);
        verify(update).update();
        verify(usersMapper, never()).selectOneByQuery(any(QueryWrapper.class));
    }

    @Test
    void emptyRoleIdsNeverProduceAnUnboundedVersionUpdate() {
        try (MockedStatic<UpdateChain> chains = mockStatic(UpdateChain.class)) {
            service.advanceVersionsForRoles(null);
            service.advanceVersionsForRoles(List.of());
            chains.verifyNoInteractions();
        }
        verifyNoInteractions(usersMapper, eventPublisher);
    }

    @Test
    void versionMutationsRequireTheCallingBusinessTransaction() throws Exception {
        for (var method : List.of(
                SystemAccountSecurityService.class.getMethod("advanceVersion", Long.class),
                SystemAccountSecurityService.class.getMethod("advanceVersionsForRoles", java.util.Collection.class))) {
            Transactional transaction = method.getAnnotation(Transactional.class);
            assertNotNull(transaction);
            assertEquals(Propagation.MANDATORY, transaction.propagation());
            assertEquals(Exception.class, transaction.rollbackFor()[0]);
        }
    }

    @SuppressWarnings("unchecked")
    private static UpdateChain<SystemUsers> updateChain() {
        UpdateChain<SystemUsers> chain = mock(UpdateChain.class, RETURNS_SELF);
        when(chain.setRaw("auth_version", "auth_version + 1")).thenReturn(chain);
        when(chain.where(any(QueryCondition.class))).thenReturn(chain);
        return chain;
    }
}
