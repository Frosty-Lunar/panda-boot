package com.panda.security.auth;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthenticationRevocationCoordinatorTest {

    private static final String SESSION_ID = "1001." + "a".repeat(32);

    @Mock private SystemSessionManager sessions;
    @Mock private StringRedisTemplate stringRedisTemplate;
    @Mock private ObjectProvider<AuthenticatedConnectionRegistry> connectionRegistries;
    @Mock private AuthenticatedConnectionRegistry firstRegistry;
    @Mock private AuthenticatedConnectionRegistry secondRegistry;
    private AuthenticationRevocationCoordinator coordinator;

    @BeforeEach
    void setUp() {
        coordinator = new AuthenticationRevocationCoordinator(sessions, stringRedisTemplate, connectionRegistries,
                new MockEnvironment().withProperty("spring.application.name", "panda"));
    }

    @Test
    void localRevocationClosesAndPublishesOnlyThePublicSessionId() {
        configureConnectionRegistries();
        when(sessions.revokeSession(SESSION_ID)).thenReturn(true);
        coordinator.revokeSession(SESSION_ID);
        verify(firstRegistry).closeBySessionId(SESSION_ID);
        verify(secondRegistry).closeBySessionId(SESSION_ID);
        ArgumentCaptor<String> payload = ArgumentCaptor.forClass(String.class);
        verify(stringRedisTemplate).convertAndSend(eq(coordinator.getRevocationChannel()), payload.capture());
        assertEquals("S|" + SESSION_ID, payload.getValue());
    }

    @Test
    void localAccountInvalidationClosesByUserIdAndPublishes() {
        configureConnectionRegistries();
        when(sessions.revokeAll(1001L)).thenReturn(true);
        coordinator.revokeAccount(1001L);
        verify(firstRegistry).closeByUserId(1001L);
        verify(secondRegistry).closeByUserId(1001L);
        verify(stringRedisTemplate).convertAndSend(coordinator.getRevocationChannel(), "A|1001");
    }

    @Test
    void remoteSessionMessageClosesWithoutRepublishing() {
        configureConnectionRegistries();
        coordinator.handleMessage("S|" + SESSION_ID);
        verify(firstRegistry).closeBySessionId(SESSION_ID);
        verify(secondRegistry).closeBySessionId(SESSION_ID);
        verifyNoInteractions(stringRedisTemplate);
    }

    @Test
    void remoteAccountMessageClosesByUserId() {
        configureConnectionRegistries();
        coordinator.handleMessage("A|1001");
        verify(firstRegistry).closeByUserId(1001L);
        verify(secondRegistry).closeByUserId(1001L);
        verifyNoInteractions(stringRedisTemplate);
    }

    @Test
    void malformedPayloadCannotCloseConnections() {
        coordinator.handleMessage(null);
        coordinator.handleMessage("S|access-token");
        coordinator.handleMessage("S|1001." + "a".repeat(31));
        coordinator.handleMessage("A|1001|-1");
        coordinator.handleMessage("A|0");
        coordinator.handleMessage("A|1001|5|extra");
        coordinator.handleMessage("x".repeat(257));
        coordinator.revokeSession("access-token");
        coordinator.revokeSession(null);
        coordinator.revokeAccount(0L);
        verifyNoInteractions(sessions, connectionRegistries, firstRegistry, secondRegistry, stringRedisTemplate);
    }

    @Test
    void redisPubSubFailureNeverPreventsLocalClosing() {
        configureConnectionRegistries();
        doThrow(new IllegalStateException("Redis unavailable")).when(stringRedisTemplate)
                .convertAndSend(anyString(), anyString());
        when(sessions.revokeSession(SESSION_ID)).thenReturn(true);
        coordinator.revokeSession(SESSION_ID);
        verify(firstRegistry).closeBySessionId(SESSION_ID);
        verify(secondRegistry).closeBySessionId(SESSION_ID);
    }

    @Test
    void oneBrokenRegistryDoesNotPreventOtherRegistriesOrBroadcast() {
        configureConnectionRegistries();
        when(sessions.revokeSession(SESSION_ID)).thenReturn(true);
        doThrow(new IllegalStateException("transport failure")).when(firstRegistry).closeBySessionId(SESSION_ID);
        coordinator.revokeSession(SESSION_ID);
        verify(secondRegistry).closeBySessionId(SESSION_ID);
        verify(stringRedisTemplate).convertAndSend(coordinator.getRevocationChannel(), "S|" + SESSION_ID);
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

    private String channel(MockEnvironment environment) {
        return new AuthenticationRevocationCoordinator(sessions, stringRedisTemplate, connectionRegistries, environment)
                .getRevocationChannel();
    }

    private void configureConnectionRegistries() {
        when(connectionRegistries.orderedStream()).thenAnswer(invocation -> Stream.of(firstRegistry, secondRegistry));
    }
}
