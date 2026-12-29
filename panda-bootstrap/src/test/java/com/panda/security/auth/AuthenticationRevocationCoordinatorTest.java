package com.panda.security.auth;

import com.panda.security.auth.SystemSessionRevokedEvent;
import com.panda.security.auth.SystemAccountAuthenticationChangedEvent;
import com.panda.security.auth.AuthenticationRevocationCoordinator;
import com.panda.security.auth.AuthenticatedConnectionRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.event.TransactionalEventListenerFactory;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthenticationRevocationCoordinatorTest {

    private static final String SID = "1001." + "a".repeat(32);
    @Mock private StringRedisTemplate stringRedisTemplate;
    @Mock private ObjectProvider<AuthenticatedConnectionRegistry> connectionRegistries;
    @Mock private AuthenticatedConnectionRegistry firstRegistry;
    @Mock private AuthenticatedConnectionRegistry secondRegistry;
    private AuthenticationRevocationCoordinator coordinator;

    @BeforeEach
    void setUp() {
        coordinator = new AuthenticationRevocationCoordinator(stringRedisTemplate, connectionRegistries,
                new MockEnvironment().withProperty("spring.application.name", "panda"));
    }

    @Test
    void localRevocationClosesStableSidAndPublishesOnlySidNotRawToken() {
        configureConnectionRegistries();
        coordinator.publishSessionRevoked(SID);
        verify(firstRegistry).closeBySessionId(SID);
        verify(secondRegistry).closeBySessionId(SID);
        ArgumentCaptor<String> payload = ArgumentCaptor.forClass(String.class);
        verify(stringRedisTemplate).convertAndSend(eq(coordinator.getRevocationChannel()), payload.capture());
        assertEquals("S|" + SID, payload.getValue());
        assertFalse(payload.getValue().contains("access-token"));
    }

    @Test
    void remoteSessionMessageClosesWithoutRepublishingOrRevokingAuthorityAgain() {
        configureConnectionRegistries();
        coordinator.handleMessage("S|" + SID);
        verify(firstRegistry).closeBySessionId(SID);
        verify(secondRegistry).closeBySessionId(SID);
        verifyNoInteractions(stringRedisTemplate);
    }

    @Test
    void remoteAccountVersionClosesOnlyBindingsBeforeThePublishedVersion() {
        configureConnectionRegistries();
        coordinator.handleMessage("A|1001|5");
        verify(firstRegistry).closeByAccountVersion(1001L, 5L);
        verify(secondRegistry).closeByAccountVersion(1001L, 5L);
        verifyNoInteractions(stringRedisTemplate);
    }

    @Test
    void malformedOldFingerprintOrSecretPayloadCannotCloseConnections() {
        coordinator.handleMessage(null);
        coordinator.handleMessage("system." + "a".repeat(64));
        coordinator.handleMessage("S|access-token");
        coordinator.handleMessage("S|1001." + "a".repeat(31));
        coordinator.handleMessage("S|9223372036854775808." + "a".repeat(32));
        coordinator.handleMessage("A|1001|-1");
        coordinator.handleMessage("A|0|5");
        coordinator.handleMessage("A|1001|9223372036854775808");
        coordinator.handleMessage("A|1001|5|extra");
        coordinator.handleMessage("x".repeat(257));
        coordinator.publishSessionRevoked("access-token");
        coordinator.publishAccountVersionChanged(0L, 5L);
        verifyNoInteractions(connectionRegistries, firstRegistry, secondRegistry, stringRedisTemplate);
    }

    @Test
    void redisPubSubFailureNeverPreventsLocalClosingOrEscapesDomainEvent() {
        configureConnectionRegistries();
        doThrow(new IllegalStateException("Redis unavailable")).when(stringRedisTemplate)
                .convertAndSend(anyString(), anyString());
        coordinator.onSessionRevoked(new SystemSessionRevokedEvent(SID));
        verify(firstRegistry).closeBySessionId(SID);
        verify(secondRegistry).closeBySessionId(SID);
    }

    @Test
    void oneBrokenRegistryDoesNotPreventOtherRegistriesOrBroadcast() {
        configureConnectionRegistries();
        doThrow(new IllegalStateException("transport failure")).when(firstRegistry).closeBySessionId(SID);
        coordinator.publishSessionRevoked(SID);
        verify(secondRegistry).closeBySessionId(SID);
        verify(stringRedisTemplate).convertAndSend(coordinator.getRevocationChannel(), "S|" + SID);
    }

    @Test
    void applicationAndProfileNamespaceIsDeterministicAndEnvironmentIsolated() {
        MockEnvironment dev = new MockEnvironment().withProperty("spring.application.name", "panda");
        dev.setActiveProfiles("dev", "local");
        MockEnvironment devReordered = new MockEnvironment().withProperty("spring.application.name", "panda");
        devReordered.setActiveProfiles("local", "dev");
        MockEnvironment prod = new MockEnvironment().withProperty("spring.application.name", "panda");
        prod.setActiveProfiles("prod");
        assertEquals(channel(dev), channel(devReordered));
        assertNotEquals(channel(dev), channel(prod));
        assertNotEquals(channel(dev), channel(new MockEnvironment().withProperty("spring.application.name", "other")));
        assertEquals("PANDA:AUTH:REVOCATION:panda:default", coordinator.getRevocationChannel());
    }

    @Test
    void explicitNamespaceOverrideMustBeSafeAndIsUsedForPublishingAndSubscription() {
        MockEnvironment environment = new MockEnvironment().withProperty("panda.auth.revocation.namespace", "panda-prod-eu");
        assertEquals("PANDA:AUTH:REVOCATION:panda-prod-eu", channel(environment));
        assertThrows(IllegalArgumentException.class, () -> channel(new MockEnvironment()
                .withProperty("panda.auth.revocation.namespace", "unsafe namespace\n")));
    }

    @Test
    void properSessionEventClosesImmediatelyWithoutManagerCoordinatorInjection() {
        configureConnectionRegistries();
        try (AnnotationConfigApplicationContext context = eventContext()) {
            context.publishEvent(new SystemSessionRevokedEvent(SID));
            verify(firstRegistry).closeBySessionId(SID);
            verify(secondRegistry).closeBySessionId(SID);
        }
    }

    @Test
    void accountVersionEventIsPublishedOnlyAfterSuccessfulTransactionCommit() {
        configureConnectionRegistries();
        try (AnnotationConfigApplicationContext context = eventContext()) {
            new TransactionTemplate(new TestTransactionManager()).executeWithoutResult(status -> {
                context.publishEvent(new SystemAccountAuthenticationChangedEvent(1001L, 5L));
                verifyNoInteractions(firstRegistry, secondRegistry, stringRedisTemplate);
            });
            verify(firstRegistry).closeByAccountVersion(1001L, 5L);
            verify(secondRegistry).closeByAccountVersion(1001L, 5L);
            verify(stringRedisTemplate).convertAndSend(coordinator.getRevocationChannel(), "A|1001|5");
        }
    }

    @Test
    void rollbackOrEventWithoutTransactionCannotCloseStillValidAccountConnections() {
        try (AnnotationConfigApplicationContext context = eventContext()) {
            new TransactionTemplate(new TestTransactionManager()).executeWithoutResult(status -> {
                context.publishEvent(new SystemAccountAuthenticationChangedEvent(1001L, 5L));
                status.setRollbackOnly();
            });
            context.publishEvent(new SystemAccountAuthenticationChangedEvent(1001L, 5L));
            verifyNoInteractions(firstRegistry, secondRegistry, stringRedisTemplate, connectionRegistries);
        }
    }

    private String channel(MockEnvironment environment) {
        return new AuthenticationRevocationCoordinator(stringRedisTemplate, connectionRegistries, environment)
                .getRevocationChannel();
    }

    private AnnotationConfigApplicationContext eventContext() {
        AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
        context.registerBean(TransactionalEventListenerFactory.class);
        context.registerBean(AuthenticationRevocationCoordinator.class, () -> coordinator);
        context.refresh();
        return context;
    }

    private void configureConnectionRegistries() {
        when(connectionRegistries.orderedStream()).thenAnswer(invocation -> Stream.of(firstRegistry, secondRegistry));
    }

    private static final class TestTransactionManager extends AbstractPlatformTransactionManager {
        @Override protected Object doGetTransaction() { return new Object(); }
        @Override protected void doBegin(Object transaction, TransactionDefinition definition) {}
        @Override protected void doCommit(DefaultTransactionStatus status) {}
        @Override protected void doRollback(DefaultTransactionStatus status) {}
    }
}
