package com.panda.mapper;

import com.panda.system.infrastructure.persistence.mapper.SystemNotificationMapper;
import com.mybatisflex.core.query.QueryWrapper;
import com.panda.common.enums.NotificationChannel;
import com.panda.system.domain.vo.notification.NotificationItemVO;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class SystemNotificationMapperTest {

    @Test
    void audienceQueriesGuardUserAndRoleTargetsWithoutLoginDomainPartitioning() {
        var mapper = mock(SystemNotificationMapper.class, CALLS_REAL_METHODS);
        doReturn(0L).when(mapper).selectCountByQuery(any(QueryWrapper.class));

        mapper.countVisibleNotification(101L, 42L);

        var query = ArgumentCaptor.forClass(QueryWrapper.class);
        verify(mapper).selectCountByQuery(query.capture());
        String sql = normalize(query.getValue().toSQL());
        assertTrue(sql.contains("target_type = 'all'"), sql);
        assertTrue(sql.contains("target_type = 'user' and exists"), sql);
        assertTrue(sql.contains("target_type = 'role' and exists"), sql);
        assertTrue(sql.contains("system_notification_target.target_id = 42"), sql);
        assertTrue(sql.contains("system_user_role.user_id = 42"), sql);
        assertTrue(sql.contains("system_role.status = 0"), sql);
        assertTrue(sql.contains("system_notification.id = 101"), sql);
        // BaseMapper supplies the root table at execution; this captured join renders receipt columns unqualified.
        assertTrue(sql.contains("left join system_user_notification on notification_id = system_notification.id"
                + " and user_id = 42 where "), sql);
        assertTrue(sql.contains("system_notification.status = 1"), sql);
        assertTrue(sql.contains("removed_time is null"), sql);
        assertFalse(sql.contains("login_type"), sql);
        assertFalse(sql.contains("platform_scope"), sql);
    }

    @Test
    void listKeepsUnreadFilteringAndBoundedPagingWithoutLegacyDomainProjection() {
        var mapper = mock(SystemNotificationMapper.class, CALLS_REAL_METHODS);
        doReturn(List.of()).when(mapper).selectListByQueryAs(any(QueryWrapper.class), eq(NotificationItemVO.class));

        mapper.selectVisibleItems(42L, false, "URGENT", null, 10, 20);

        var query = ArgumentCaptor.forClass(QueryWrapper.class);
        verify(mapper).selectListByQueryAs(query.capture(), eq(NotificationItemVO.class));
        String sql = normalize(query.getValue().toSQL());
        assertTrue(sql.contains("system_notification.status = 1"), sql);
        assertTrue(sql.contains("read_time is null"), sql);
        assertTrue(sql.contains("priority = 'urgent'"), sql);
        assertTrue(sql.contains("limit"), sql);
        assertTrue(sql.contains("20"), sql);
        assertTrue(sql.contains("10"), sql);
        assertFalse(sql.contains("login_type"), sql);
        assertFalse(sql.contains("platform_scope"), sql);
    }

    @Test
    void audienceCountReusesTheVisibilityRulesButCorrelatesOnTheUsersTable() {
        var mapper = mock(SystemNotificationMapper.class, CALLS_REAL_METHODS);
        doReturn(0L).when(mapper).selectCountByQuery(any(QueryWrapper.class));

        mapper.countAudience(101L, false, false);

        var query = ArgumentCaptor.forClass(QueryWrapper.class);
        verify(mapper).selectCountByQuery(query.capture());
        String sql = normalize(query.getValue().toSQL());
        assertTrue(sql.contains("from system_users"), sql);
        assertTrue(sql.contains("status = 0"), sql);
        // 包含段：指定用户或角色成员
        assertTrue(sql.contains("mode = 'include'"), sql);
        assertTrue(sql.contains("system_notification_target.target_id = system_users.id"), sql);
        assertTrue(sql.contains("system_user_role.user_id = system_users.id"), sql);
        // 排除段：命中任意排除规则即不计入
        assertTrue(sql.contains("mode = 'exclude'"), sql);
        assertTrue(sql.contains("not exists"), sql);
        assertTrue(sql.contains("notification_id = 101"), sql);
    }

    @Test
    void audienceCountShortCircuitsForExcludeAllAndSkipsIncludePredicateForIncludeAll() {
        var excluded = mock(SystemNotificationMapper.class, CALLS_REAL_METHODS);
        assertEquals(0L, excluded.countAudience(101L, true, true));
        verify(excluded, never()).selectCountByQuery(any(QueryWrapper.class));

        var everyone = mock(SystemNotificationMapper.class, CALLS_REAL_METHODS);
        doReturn(0L).when(everyone).selectCountByQuery(any(QueryWrapper.class));
        everyone.countAudience(101L, true, false);

        var query = ArgumentCaptor.forClass(QueryWrapper.class);
        verify(everyone).selectCountByQuery(query.capture());
        String sql = normalize(query.getValue().toSQL());
        assertFalse(sql.contains("mode = 'include'"), sql);
        assertTrue(sql.contains("mode = 'exclude'"), sql);
    }

    @Test
    void receiptCountOnlyCountsConfirmedRows() {
        var mapper = mock(SystemNotificationMapper.class, CALLS_REAL_METHODS);
        doReturn(0L).when(mapper).selectCountByQuery(any(QueryWrapper.class));

        mapper.countReceipts(5L);

        var query = ArgumentCaptor.forClass(QueryWrapper.class);
        verify(mapper).selectCountByQuery(query.capture());
        String sql = normalize(query.getValue().toSQL());
        assertTrue(sql.contains("from system_user_notification"), sql);
        assertTrue(sql.contains("notification_id = 5"), sql);
        assertTrue(sql.contains("receipt_time is not null"), sql);
    }

    @Test
    void channelFilterMatchesDeliverChannelsByContainedCodeAndIgnoresUnknownCodes() {
        var filtered = mock(SystemNotificationMapper.class, CALLS_REAL_METHODS);
        doReturn(List.of()).when(filtered).selectListByQueryAs(any(QueryWrapper.class), eq(NotificationItemVO.class));

        filtered.selectVisibleItems(42L, null, null, "pinned", null, 5);

        var filteredQuery = ArgumentCaptor.forClass(QueryWrapper.class);
        verify(filtered).selectListByQueryAs(filteredQuery.capture(), eq(NotificationItemVO.class));
        String filteredSql = normalize(filteredQuery.getValue().toSQL());
        assertTrue(filteredSql.contains("deliver_channels like '%pinned%'"), filteredSql);

        var unfiltered = mock(SystemNotificationMapper.class, CALLS_REAL_METHODS);
        doReturn(List.of()).when(unfiltered).selectListByQueryAs(any(QueryWrapper.class), eq(NotificationItemVO.class));

        unfiltered.selectVisibleItems(42L, null, null, "not-a-channel", null, 5);

        var unfilteredQuery = ArgumentCaptor.forClass(QueryWrapper.class);
        verify(unfiltered).selectListByQueryAs(unfilteredQuery.capture(), eq(NotificationItemVO.class));
        String unfilteredSql = normalize(unfilteredQuery.getValue().toSQL());
        assertFalse(unfilteredSql.contains("deliver_channels like"), unfilteredSql);
        assertFalse(unfilteredSql.contains("priority ="), unfilteredSql);
    }

    @Test
    void visibleCountAppliesTheSameChannelContainmentAsTheList() {
        var mapper = mock(SystemNotificationMapper.class, CALLS_REAL_METHODS);
        doReturn(0L).when(mapper).selectCountByQuery(any(QueryWrapper.class));

        mapper.countVisibleItems(42L, null, null, "POPUP");

        var query = ArgumentCaptor.forClass(QueryWrapper.class);
        verify(mapper).selectCountByQuery(query.capture());
        assertTrue(normalize(query.getValue().toSQL()).contains("deliver_channels like '%popup%'"));
    }

    @Test
    void channelQueriesShareVisibilityOrderingAndCarryTheAttachmentPayload() {
        var mapper = mock(SystemNotificationMapper.class, CALLS_REAL_METHODS);
        doReturn(List.of()).when(mapper).selectListByQueryAs(any(QueryWrapper.class), eq(NotificationItemVO.class));

        mapper.selectChannelItems(42L, NotificationChannel.BANNER, null, 10);

        var query = ArgumentCaptor.forClass(QueryWrapper.class);
        verify(mapper).selectListByQueryAs(query.capture(), eq(NotificationItemVO.class));
        String sql = normalize(query.getValue().toSQL());
        assertTrue(sql.contains("system_notification.status = 1"), sql);
        assertTrue(sql.contains("left join system_user_notification"), sql);
        assertTrue(sql.contains("deliver_channels like '%banner%'"), sql);
        assertTrue(sql.contains("attachments"), sql);
        assertTrue(sql.contains("isread"), sql);
        assertTrue(sql.contains("receipttime"), sql);
        assertTrue(sql.contains("order by"), sql);
        assertTrue(sql.contains("create_time desc"), sql);
        assertTrue(sql.contains("limit"), sql);
        assertFalse(sql.contains("priority ="), sql);
    }

    private static String normalize(String sql) {
        return sql.replace("`", "").replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }
}
