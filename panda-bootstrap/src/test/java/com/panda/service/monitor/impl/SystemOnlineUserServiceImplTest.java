package com.panda.service.monitor.impl;

import com.panda.common.exception.BusinessException;
import com.panda.security.auth.AuthenticationRevocationCoordinator;
import com.panda.security.auth.SystemSessionManager;
import com.panda.security.auth.SystemSessionManager.Terminal;
import com.panda.system.application.service.monitor.impl.SystemOnlineUserServiceImpl;
import com.panda.system.domain.dto.monitor.onlineuser.OnlineUserQueryDTO;
import com.panda.system.domain.entity.SystemUsers;
import com.panda.system.domain.repository.SystemUsersRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SystemOnlineUserServiceImplTest {
    private static final long NOW = Instant.parse("2026-11-13T10:00:00Z").toEpochMilli();
    private static final String SESSION_ID = "1001." + "a".repeat(32);
    @Mock private SystemSessionManager sessions;
    @Mock private SystemUsersRepository users;
    @Mock private AuthenticationRevocationCoordinator revocationCoordinator;


    @Test
    void pageProjectsPublicSessionIdAndExpiryTimes() {
        when(sessions.listAllTerminals(100_000)).thenReturn(List.of(terminal()));
        when(users.listIdentities(any())).thenReturn(List.of(account(1001L)));

        var result = service().pageQuery(new OnlineUserQueryDTO());

        assertEquals(1L, result.getTotal());
        var row = result.getRecords().getFirst();
        assertEquals(SESSION_ID, row.getSessionId());
        assertEquals("current-name", row.getUsername());
        assertEquals("browser-device", row.getDeviceId());
        assertEquals("127.0.0.1", row.getLoginIp());
        assertEquals("本地", row.getLoginLocation());
        assertEquals(LocalDateTime.ofInstant(Instant.ofEpochMilli(NOW - 10_000), ZoneId.systemDefault()), row.getLastSeenAt());
        assertEquals(LocalDateTime.ofInstant(Instant.ofEpochMilli(NOW + 7_200_000), ZoneId.systemDefault()), row.getRefreshExpiresAt());
        verifyNoInteractions(revocationCoordinator);
    }

    @Test
    void nameFilterResolvesAccountsBeforeEnumeratingTerminalsAndIpFiltersExactly() {
        var query = new OnlineUserQueryDTO();
        query.setUsername("current");
        query.setRealName("测试");
        query.setLoginIp(" 127.0.0.1 ");
        when(users.listIdsByUsernameAndRealName("current", "测试", 501)).thenReturn(List.of(account(1001L)));
        when(sessions.listTerminals(List.of(1001L))).thenReturn(List.of(terminal()));

        var result = service().pageQuery(query);

        assertEquals(1L, result.getTotal());
        verify(sessions).listTerminals(List.of(1001L));
        verify(users).listIdsByUsernameAndRealName("current", "测试", 501);
    }

    @Test
    void unmatchedAccountFilterDoesNotFallBackToAllSessions() {
        var query = new OnlineUserQueryDTO();
        query.setUsername("not-found");
        when(users.listIdsByUsernameAndRealName("not-found", null, 501)).thenReturn(List.of());

        var result = service().pageQuery(query);

        assertEquals(0L, result.getTotal());
        assertTrue(result.getRecords().isEmpty());
        verifyNoInteractions(sessions);
    }

    @Test
    void excessiveAccountFilterRequiresNarrowerCriteriaInsteadOfGlobalScan() {
        var query = new OnlineUserQueryDTO();
        query.setRealName("测试");
        when(users.listIdsByUsernameAndRealName(null, "测试", 501)).thenReturn(
                java.util.stream.LongStream.rangeClosed(1, 501).mapToObj(this::account).toList());

        assertThrows(BusinessException.class, () -> service().pageQuery(query));
        verifyNoInteractions(sessions);
    }

    @Test
    void unavailableSessionProjectionIsAnErrorNotAnEmptyList() {
        when(sessions.listAllTerminals(100_000)).thenThrow(new IllegalStateException("storage unavailable"));
        assertThrows(IllegalStateException.class, () -> service().pageQuery(new OnlineUserQueryDTO()));
        verifyNoInteractions(users);
    }

    @Test
    void emptyProjectionReturnsEmptyPageWithoutResolvingUsers() {
        when(sessions.listAllTerminals(100_000)).thenReturn(List.of());
        var result = service().pageQuery(new OnlineUserQueryDTO());
        assertEquals(0L, result.getTotal());
        assertTrue(result.getRecords().isEmpty());
        verifyNoInteractions(users);
    }

    @Test
    void statisticsExposeDistinctUsersAndTerminalCount() {
        when(sessions.listAllTerminals(100_000)).thenReturn(List.of(terminal()));
        var stats = service().getStats();
        assertEquals(1L, stats.getOnlineUserCount());
        assertEquals(1L, stats.getOnlineTerminalCount());
        assertNotNull(stats.getSampledAt());
    }

    @Test
    void invalidPaginationNeverReachesAuthority() {
        var query = new OnlineUserQueryDTO();
        query.setPageNo(0);
        assertThrows(BusinessException.class, () -> service().pageQuery(query));
        query.setPageNo(1);
        query.setPageSize(-1);
        assertThrows(BusinessException.class, () -> service().pageQuery(query));
        verifyNoInteractions(sessions, users, revocationCoordinator);
    }

    private SystemOnlineUserServiceImpl service() {
        return new SystemOnlineUserServiceImpl(sessions, users, revocationCoordinator);
    }

    private SystemUsers account(long id) {
        var user = new SystemUsers();
        user.setId(id);
        user.setUsername("current-name");
        user.setRealName("测试账号");
        return user;
    }

    private static Terminal terminal() {
        return new Terminal(SESSION_ID, 1001L, "browser-device", "login-name", "测试账号", "127.0.0.1", null,
                NOW - 60_000, NOW - 10_000, NOW + 3_600_000, NOW + 7_200_000);
    }
}
