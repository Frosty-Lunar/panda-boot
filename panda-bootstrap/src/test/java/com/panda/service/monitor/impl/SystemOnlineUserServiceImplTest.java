package com.panda.service.monitor.impl;

import com.panda.system.application.service.monitor.impl.SystemOnlineUserServiceImpl;
import com.panda.security.auth.SystemSessionStore;
import com.mybatisflex.core.query.QueryWrapper;
import com.panda.common.exception.BusinessException;
import com.panda.system.domain.dto.monitor.onlineuser.OnlineUserQueryDTO;
import com.panda.system.domain.entity.SystemUsers;
import com.panda.system.infrastructure.persistence.mapper.SystemUsersMapper;
import com.panda.security.auth.SystemSessionManager;
import com.panda.security.auth.SystemSessionStore.SessionPage;
import com.panda.security.auth.SystemSessionStore.SessionRecord;
import com.panda.security.auth.SystemSessionStore.SessionStats;
import com.panda.security.auth.SystemSessionStore.TerminalMetadata;
import com.panda.system.application.service.SystemAccountSecurityService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;
import java.util.stream.LongStream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SystemOnlineUserServiceImplTest {
    private static final long NOW = Instant.parse("2026-11-13T10:00:00Z").toEpochMilli();
    private static final String SID = "1001.0123456789abcdef0123456789abcdef";
    @Mock private SystemSessionManager sessions;
    @Mock private SystemUsersMapper users;
    @Mock private SystemAccountSecurityService security;

    @Test
    void pageUsesBoundedSessionIndexAndNeverExposesCredentialFingerprints() {
        when(sessions.querySessions(0, 10, null, null)).thenReturn(page(List.of(record()), 41));
        when(users.selectListByQuery(any(QueryWrapper.class))).thenReturn(List.of(account(1001L)));

        var result = service().pageQuery(new OnlineUserQueryDTO());

        assertEquals(41L, result.getTotal());
        assertEquals(1, result.getRecords().size());
        var row = result.getRecords().getFirst();
        assertEquals(SID, row.getSessionId());
        assertEquals("current-name", row.getUsername());
        assertEquals("browser-device", row.getDeviceId());
        assertEquals("127.0.0.1", row.getLoginIp());
        assertEquals("本地", row.getLoginLocation());
        assertEquals(60L, row.getDuration());
        assertEquals("1分钟", row.getDurationFormatted());
        assertNotNull(row.getLastSeenAt());
        assertNotNull(row.getRefreshExpiresAt());
        assertFalse(row.toString().contains("private-access-fingerprint"));
        assertFalse(row.toString().contains("private-refresh-digest"));
        verifyNoInteractions(security);
    }

    @Test
    void nameResolutionOccursBeforePaginationAndIpUsesExactIndexedFilter() {
        var query = new OnlineUserQueryDTO();
        query.setUsername("current");
        query.setRealName("测试");
        query.setLoginIp(" 127.0.0.1 ");
        query.setPageNo(3);
        query.setPageSize(5);
        when(users.selectListByQuery(any(QueryWrapper.class))).thenReturn(List.of(account(1001L)));
        when(sessions.querySessions(10, 5, Set.of(1001L), "127.0.0.1"))
                .thenReturn(page(List.of(record()), 29));

        var result = service().pageQuery(query);

        assertEquals(29L, result.getTotal());
        verify(sessions).querySessions(10, 5, Set.of(1001L), "127.0.0.1");
        verify(users, times(2)).selectListByQuery(any(QueryWrapper.class));
    }

    @Test
    void unmatchedAccountFilterDoesNotFallBackToAllSessions() {
        var query = new OnlineUserQueryDTO();
        query.setUsername("not-found");
        when(users.selectListByQuery(any(QueryWrapper.class))).thenReturn(List.of());

        var result = service().pageQuery(query);

        assertEquals(0L, result.getTotal());
        assertTrue(result.getRecords().isEmpty());
        verifyNoInteractions(sessions);
    }

    @Test
    void excessiveAccountFilterRequiresNarrowerCriteriaInsteadOfGlobalScan() {
        var query = new OnlineUserQueryDTO();
        query.setRealName("测试");
        when(users.selectListByQuery(any(QueryWrapper.class))).thenReturn(
                LongStream.rangeClosed(1, 501).mapToObj(this::account).toList());

        assertThrows(BusinessException.class, () -> service().pageQuery(query));
        verifyNoInteractions(sessions);
    }

    @Test
    void unavailableSessionProjectionIsAnErrorNotAnEmptyList() {
        when(sessions.querySessions(0, 10, null, null)).thenThrow(new IllegalStateException("storage unavailable"));
        assertThrows(IllegalStateException.class, () -> service().pageQuery(new OnlineUserQueryDTO()));
        verifyNoInteractions(users);
    }

    @Test
    void emptyPageRetainsProjectionTotalRatherThanInventingCountFromPageLength() {
        when(sessions.querySessions(0, 10, null, null)).thenReturn(page(List.of(), 31));
        var result = service().pageQuery(new OnlineUserQueryDTO());
        assertEquals(31L, result.getTotal());
        assertTrue(result.getRecords().isEmpty());
        verifyNoInteractions(users);
    }

    @Test
    void statisticsExposeExactCountsWithoutDomainSplits() {
        when(sessions.getStats()).thenReturn(new SessionStats(7, 13, NOW));
        var stats = service().getStats();
        assertEquals(7L, stats.getOnlineUserCount());
        assertEquals(13L, stats.getOnlineTerminalCount());
        assertEquals(LocalDateTime.ofInstant(Instant.ofEpochMilli(NOW), ZoneId.systemDefault()), stats.getSampledAt());
        verifyNoInteractions(users, security);
    }

    @Test
    void singleRevokeUsesStableSessionIdentityAndPropagatesFailure() {
        when(sessions.revokeSession(SID)).thenReturn(true);
        assertTrue(service().revokeSession(SID));
        verify(sessions).revokeSession(SID);
        verifyNoInteractions(users, security);
    }

    @Test
    void accountRevokeAdvancesDurableBarrierWithoutScanningOrDependingOnRedis() {
        assertTrue(service().revokeAll(1001L));
        verify(security).advanceVersion(1001L);
        verifyNoInteractions(sessions, users);
        doThrow(new BusinessException("missing account")).when(security).advanceVersion(2002L);
        assertThrows(BusinessException.class, () -> service().revokeAll(2002L));
    }

    @Test
    void invalidPaginationNeverReachesDatabaseOrRedis() {
        var query = new OnlineUserQueryDTO();
        query.setPageNo(0);
        assertThrows(BusinessException.class, () -> service().pageQuery(query));
        query.setPageNo(1);
        query.setPageSize(-1);
        assertThrows(BusinessException.class, () -> service().pageQuery(query));
        verifyNoInteractions(sessions, users, security);
    }

    private SystemOnlineUserServiceImpl service() {
        return new SystemOnlineUserServiceImpl(sessions, users, security);
    }

    private SystemUsers account(long id) {
        var user = new SystemUsers();
        user.setId(id);
        user.setUsername("current-name");
        user.setRealName("测试账号");
        return user;
    }

    private static SessionPage page(List<SessionRecord> records, long total) {
        return new SessionPage(records, total, 10, total > 10, NOW);
    }

    private static SessionRecord record() {
        return new SessionRecord(SID, 1001L, 2, 4, "ACTIVE", NOW - 60_000, NOW + 86_400_000,
                NOW + 3_600_000, NOW - 10_000, "private-refresh-digest", "private-access-fingerprint",
                NOW + 600_000, "", 0, "", 0,
                new TerminalMetadata("browser-device", "login-name", "测试账号", "127.0.0.1", null));
    }
}
