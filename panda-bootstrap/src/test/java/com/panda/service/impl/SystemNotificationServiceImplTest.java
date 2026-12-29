package com.panda.service.impl;

import com.panda.system.application.service.impl.SystemNotificationServiceImpl;
import com.panda.common.entity.PageResult;
import com.panda.common.enums.NotificationChannel;
import com.panda.common.exception.BusinessException;
import com.panda.system.domain.dto.notification.AddSystemNotificationDTO;
import com.panda.system.domain.dto.notification.NotificationTargetRuleDTO;
import com.panda.system.domain.dto.notification.QuerySystemNotificationDTO;
import com.panda.system.domain.dto.notification.UpdateSystemNotificationDTO;
import com.panda.system.domain.entity.SystemNotification;
import com.panda.system.domain.entity.SystemNotificationTarget;
import com.panda.system.domain.entity.SystemRole;
import com.panda.system.domain.entity.SystemUsers;
import com.panda.system.domain.vo.notification.NotificationItemVO;
import com.panda.system.domain.vo.notification.QuerySystemNotificationVO;
import com.panda.system.infrastructure.persistence.mapper.SystemNotificationMapper;
import com.panda.system.infrastructure.persistence.mapper.SystemNotificationTargetMapper;
import com.panda.system.application.service.SystemRoleService;
import com.panda.system.application.service.SystemUsersService;
import com.panda.system.application.service.notification.NotificationReminderSender;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import org.junit.jupiter.api.Test;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 通知写侧契约：状态生命周期、展示渠道、阅读要求、受众规则与「配置必须真正生效」的提醒投递。
 */
class SystemNotificationServiceImplTest {

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Test
    void draftDefaultsToDraftStatusBoardChannelAndNoReminder() {
        Fixture fixture = new Fixture();

        assertTrue(fixture.service.createNotification(emailAwareDto()));

        SystemNotification saved = fixture.service.savedEntity;
        assertEquals(0, saved.getStatus());
        assertEquals("RULES", saved.getTargetType());
        assertEquals(1, saved.getTargetIncludeAll());
        assertEquals(0, saved.getTargetExcludeAll());
        assertEquals("BOARD", saved.getDeliverChannels());
        assertEquals(0, saved.getReadRequired());
        assertEquals("INAPP", saved.getRemindChannels());
        assertEquals("今晚 22:00 起滚动发布", saved.getSummary());
        assertTrue(fixture.inApp.sent.isEmpty());
        verify(fixture.targetMapper).deleteByNotificationId(100L);
        verify(fixture.targetMapper, never()).insertBatch(anyList());
    }

    @Test
    void publishedNotificationDispatchesToItsConfiguredReminderChannels() {
        Fixture fixture = new Fixture();
        AddSystemNotificationDTO dto = emailAwareDto();
        dto.setStatus(1);

        assertTrue(fixture.service.createNotification(dto));

        assertEquals(1, fixture.inApp.sent.size());
        assertEquals(100L, fixture.inApp.sent.getFirst().getId());
    }

    @Test
    void reminderChannelWithoutRegisteredSenderIsRejectedInsteadOfSilentlyIgnored() {
        Fixture fixture = new Fixture();
        AddSystemNotificationDTO dto = emailAwareDto();
        dto.setStatus(1);
        dto.setRemindChannels("SMS");

        assertThrows(BusinessException.class, () -> fixture.service.createNotification(dto));
        assertNull(fixture.service.savedEntity);
    }

    @Test
    void emptyReminderChannelsDisablesThePublishReminder() {
        Fixture fixture = new Fixture();
        AddSystemNotificationDTO dto = emailAwareDto();
        dto.setStatus(1);
        dto.setRemindChannels("");

        assertTrue(fixture.service.createNotification(dto));

        assertEquals("", fixture.service.savedEntity.getRemindChannels());
        assertTrue(fixture.inApp.sent.isEmpty());
    }

    @Test
    void scheduledNotificationMustCarryAFutureStartTimeAndAnOrderedWindow() {
        Fixture fixture = new Fixture();
        AddSystemNotificationDTO missingStart = emailAwareDto();
        missingStart.setStatus(3);
        assertThrows(BusinessException.class, () -> fixture.service.createNotification(missingStart));

        AddSystemNotificationDTO pastStart = emailAwareDto();
        pastStart.setStatus(3);
        pastStart.setPublishTime(format(LocalDateTime.now().minusHours(1)));
        assertThrows(BusinessException.class, () -> fixture.service.createNotification(pastStart));

        AddSystemNotificationDTO reversedWindow = emailAwareDto();
        reversedWindow.setStatus(3);
        reversedWindow.setPublishTime(format(LocalDateTime.now().plusDays(2)));
        reversedWindow.setPublishEndTime(format(LocalDateTime.now().plusDays(1)));
        assertThrows(BusinessException.class, () -> fixture.service.createNotification(reversedWindow));

        AddSystemNotificationDTO valid = emailAwareDto();
        valid.setStatus(3);
        valid.setPublishTime(format(LocalDateTime.now().plusDays(1)));
        valid.setPublishEndTime(format(LocalDateTime.now().plusDays(3)));
        assertTrue(fixture.service.createNotification(valid));
        assertEquals(3, fixture.service.savedEntity.getStatus());
        assertTrue(fixture.inApp.sent.isEmpty());
    }

    @Test
    void deliverChannelsAlwaysKeepBoardAndRejectUnknownCodes() {
        Fixture dedupe = new Fixture();
        AddSystemNotificationDTO mixedCase = emailAwareDto();
        mixedCase.setDeliverChannels(List.of("pinned", "POPUP", "Pinned"));
        assertTrue(dedupe.service.createNotification(mixedCase));
        assertEquals("BOARD,POPUP,PINNED", dedupe.service.savedEntity.getDeliverChannels());

        Fixture empty = new Fixture();
        AddSystemNotificationDTO none = emailAwareDto();
        none.setDeliverChannels(List.of());
        assertTrue(empty.service.createNotification(none));
        assertEquals("BOARD", empty.service.savedEntity.getDeliverChannels());

        Fixture unknown = new Fixture();
        AddSystemNotificationDTO bad = emailAwareDto();
        bad.setDeliverChannels(List.of("FOO"));
        assertThrows(BusinessException.class, () -> unknown.service.createNotification(bad));
    }

    @Test
    void readRequiredOutOfRangeIsRejected() {
        Fixture fixture = new Fixture();
        AddSystemNotificationDTO dto = emailAwareDto();
        dto.setReadRequired(3);

        assertThrows(BusinessException.class, () -> fixture.service.createNotification(dto));
    }

    @Test
    void legacyAllScopeIsStoredAsRulesWithIncludeAllFlag() {
        Fixture fixture = new Fixture();
        AddSystemNotificationDTO dto = emailAwareDto();
        dto.setTargetRules(null);
        dto.setTargetType("ALL");

        assertTrue(fixture.service.createNotification(dto));

        SystemNotification saved = fixture.service.savedEntity;
        assertEquals("RULES", saved.getTargetType());
        assertEquals(1, saved.getTargetIncludeAll());
        assertTrue(saved.getTargetRules().contains("\"ALL\""));
        verify(fixture.targetMapper, never()).insertBatch(anyList());
    }

    @Test
    void legacyUserScopeIsValidatedAgainstEnabledAccountsBeforePersisting() {
        Fixture fixture = new Fixture();
        when(fixture.usersService.listByIds(any())).thenReturn(List.of(user(7L, 0)));
        AddSystemNotificationDTO dto = emailAwareDto();
        dto.setTargetRules(null);
        dto.setTargetType("USER");
        dto.setTargetIds(List.of(7L));

        assertTrue(fixture.service.createNotification(dto));

        assertEquals(0, fixture.service.savedEntity.getTargetIncludeAll());
        verify(fixture.targetMapper).insertBatch(argThat(argument -> argument.size() == 1
                && argument.iterator().next().getTargetId().equals(7L)
                && "USER".equals(argument.iterator().next().getTargetType())
                && "INCLUDE".equals(argument.iterator().next().getMode())));
    }

    @Test
    void disabledTargetAccountIsRejected() {
        Fixture fixture = new Fixture();
        when(fixture.usersService.listByIds(any())).thenReturn(List.of(user(7L, 1)));
        AddSystemNotificationDTO dto = emailAwareDto();
        dto.setTargetRules(null);
        dto.setTargetType("USER");
        dto.setTargetIds(List.of(7L));

        assertThrows(BusinessException.class, () -> fixture.service.createNotification(dto));
        assertNull(fixture.service.savedEntity);
    }

    @Test
    void explicitRuleSegmentsWinOverLegacyAndSupportExclusion() {
        Fixture fixture = new Fixture();
        when(fixture.usersService.listByIds(any())).thenReturn(List.of(user(7L, 0)));
        when(fixture.roleService.listByIds(any())).thenReturn(List.of(role(3L, 0)));
        AddSystemNotificationDTO dto = emailAwareDto();
        dto.setTargetType("ALL");
        dto.setTargetRules(List.of(
                NotificationTargetRuleDTO.builder().mode("INCLUDE").targetType("USER").ids(List.of(7L)).build(),
                NotificationTargetRuleDTO.builder().mode("EXCLUDE").targetType("ROLE").ids(List.of(3L)).build()
        ));

        assertTrue(fixture.service.createNotification(dto));

        SystemNotification saved = fixture.service.savedEntity;
        assertEquals(0, saved.getTargetIncludeAll());
        assertEquals(0, saved.getTargetExcludeAll());
        verify(fixture.targetMapper).insertBatch(argThat(argument -> argument.size() == 2
                && argument.stream().anyMatch(target -> "EXCLUDE".equals(target.getMode())
                        && "ROLE".equals(target.getTargetType()))));
    }

    @Test
    void unknownRuleModeIsRejected() {
        Fixture fixture = new Fixture();
        AddSystemNotificationDTO dto = emailAwareDto();
        dto.setTargetRules(List.of(
                NotificationTargetRuleDTO.builder().mode("MAYBE").targetType("USER").ids(List.of(7L)).build()));

        assertThrows(BusinessException.class, () -> fixture.service.createNotification(dto));
    }

    @Test
    void updateDispatchesOnlyWhenTheNotificationBecomesPublished() {
        Fixture becomingPublished = new Fixture();
        becomingPublished.service.existing = notification(5L, 0);
        assertTrue(becomingPublished.service.updateNotification(5L, updateDto(1)));
        assertEquals(List.of(1), becomingPublished.service.writtenStatuses());
        assertEquals(1, becomingPublished.inApp.sent.size());

        Fixture stillPublished = new Fixture();
        stillPublished.service.existing = notification(5L, 1);
        assertTrue(stillPublished.service.updateNotification(5L, updateDto(1)));
        assertEquals(List.of(1), stillPublished.service.writtenStatuses());
        assertTrue(stillPublished.inApp.sent.isEmpty());
    }

    @Test
    void quickStatusUpdateOnlySupportsPublishAndWithdraw() {
        Fixture fixture = new Fixture();
        fixture.service.existing = notification(5L, 0);

        assertThrows(BusinessException.class, () -> fixture.service.updateNotificationStatus(5L, 0));
        assertTrue(fixture.service.updateNotificationStatus(5L, 1));
        assertEquals(1, fixture.inApp.sent.size());
        assertTrue(fixture.service.updateNotificationStatus(5L, 2));
        assertEquals(1, fixture.inApp.sent.size());
    }

    @Test
    void deleteFailureIsReportedAndTargetsAreClearedFirst() {
        Fixture fixture = new Fixture();
        fixture.service.existing = notification(5L, 1);
        fixture.service.removeResult = false;

        assertThrows(BusinessException.class, () -> fixture.service.deleteNotification(5L));
        verify(fixture.targetMapper).deleteByNotificationId(5L);
    }

    @Test
    void pageFilterMatchesTheAudienceTypeActuallyStoredInRuleSegments() {
        Fixture all = new Fixture();
        all.service.pageResult = pageOf(notification(9L, 1));
        all.service.pageNotifications(query("ALL"));
        assertTrue(normalizedSql(all.service.pageQueries.getFirst()).contains("target_include_all = 1"));

        Fixture user = new Fixture();
        user.service.pageResult = pageOf(notification(9L, 1));
        when(user.targetMapper.selectByNotificationIds(any())).thenReturn(List.of(
                SystemNotificationTarget.builder()
                        .notificationId(9L).targetId(7L).targetType("USER").mode("INCLUDE").build()));
        PageResult<QuerySystemNotificationVO> result = user.service.pageNotifications(query("USER"));
        String sql = normalizedSql(user.service.pageQueries.getFirst());
        assertTrue(sql.contains("exists"), sql);
        assertEquals(1L, result.getTotal());
        assertEquals(List.of(7L), result.getRecords().getFirst().getTargetIds());
    }

    @Test
    void paginationMapsStoredChannelsAndRuleSegmentsBackForTheAdminForm() {
        Fixture fixture = new Fixture();
        SystemNotification stored = notification(9L, 1);
        stored.setDeliverChannels("BOARD,PINNED");
        stored.setTargetRules("[{\"mode\":\"INCLUDE\",\"targetType\":\"ALL\",\"ids\":[]}]");
        fixture.service.pageResult = pageOf(stored);

        PageResult<QuerySystemNotificationVO> result = fixture.service.pageNotifications(query(null));

        QuerySystemNotificationVO record = result.getRecords().getFirst();
        assertEquals(List.of("BOARD", "PINNED"), record.getDeliverChannels());
        assertEquals(1, record.getTargetRules().size());
        assertEquals("ALL", record.getTargetRules().getFirst().getTargetType());
    }

    @Test
    void categoryFilterIsPassedToTheDatabaseInsteadOfBeingIgnored() {
        Fixture fixture = new Fixture();
        fixture.service.pageResult = pageOf(notification(9L, 1));

        QuerySystemNotificationDTO dto = new QuerySystemNotificationDTO();
        dto.setCategory("system");
        fixture.service.pageNotifications(dto);

        String sql = normalizedSql(fixture.service.pageQueries.getFirst());
        assertTrue(sql.contains("category = 'system'"), sql);
    }

    @Test
    void receiptStatsUseTheSameAudienceScopeAsVisibility() {
        Fixture fixture = new Fixture();
        SystemNotification stored = notification(5L, 1);
        stored.setReadRequired(2);
        stored.setTargetIncludeAll(1);
        stored.setTargetExcludeAll(0);
        fixture.service.existing = stored;
        when(fixture.notificationMapper.countAudience(5L, true, false)).thenReturn(18L);
        when(fixture.notificationMapper.countReceipts(5L)).thenReturn(7L);

        var stats = fixture.service.getReceiptStats(5L);

        assertEquals(5L, stats.getNotificationId());
        assertEquals(2, stats.getReadRequired());
        assertEquals(18L, stats.getAudienceCount());
        assertEquals(7L, stats.getReceiptCount());
    }

    @Test
    void scheduledJobPublishesDueNotificationsAndExpiresClosedWindows() {
        Fixture fixture = new Fixture();
        SystemNotification due = notification(1L, 3);
        due.setPublishTime(LocalDateTime.now().minusMinutes(1));
        due.setRemindChannels("INAPP");
        SystemNotification missedWindow = notification(2L, 3);
        missedWindow.setPublishTime(LocalDateTime.now().minusDays(2));
        missedWindow.setPublishEndTime(LocalDateTime.now().minusDays(1));
        SystemNotification expired = notification(3L, 1);
        expired.setPublishEndTime(LocalDateTime.now().minusMinutes(1));
        fixture.service.listBatches = List.of(List.of(due, missedWindow), List.of(expired));

        int transitioned = fixture.service.publishDueScheduledNotifications();

        assertEquals(3, transitioned);
        assertEquals(List.of(1, 4, 4), fixture.service.writtenStatuses());
        assertEquals(1, fixture.inApp.sent.size());
        assertEquals(1L, fixture.inApp.sent.getFirst().getId());
    }

    @Test
    void receiverBoundQueriesClampLimitsAndRequireAnAccount() {
        Fixture fixture = new Fixture();
        when(fixture.notificationMapper.selectChannelItems(42L, NotificationChannel.POPUP, Boolean.FALSE, 20))
                .thenReturn(List.of(NotificationItemVO.builder().id(1L).build()));
        fixture.service.listMyPopups(42L, 999);
        verify(fixture.notificationMapper).selectChannelItems(42L, NotificationChannel.POPUP, Boolean.FALSE, 20);

        fixture.service.listMyBanners(42L, 999);
        verify(fixture.notificationMapper).selectChannelItems(42L, NotificationChannel.BANNER, null, 10);

        Fixture anonymous = new Fixture();
        assertThrows(BusinessException.class, () -> anonymous.service.listMyPinned(null, 5));
        verifyNoInteractions(anonymous.notificationMapper);
    }

    @Test
    void channelListsHydrateStoredAttachmentsForEveryDeliverySurface() {
        Fixture fixture = new Fixture();
        NotificationItemVO pinned = NotificationItemVO.builder()
                .id(1L)
                .attachments("[{\"name\":\"升级说明.pdf\",\"url\":\"/api/system/file/1/download\",\"size\":10240}]")
                .build();
        when(fixture.notificationMapper.selectChannelItems(42L, NotificationChannel.PINNED, null, 5))
                .thenReturn(List.of(pinned));

        List<NotificationItemVO> items = fixture.service.listMyPinned(42L, 5);

        assertEquals(1, items.size());
        assertEquals(1, items.getFirst().getAttachmentList().size());
        assertEquals("升级说明.pdf", items.getFirst().getAttachmentList().getFirst().getName());
        assertEquals("/api/system/file/1/download", items.getFirst().getAttachmentList().getFirst().getUrl());
    }

    @Test
    void malformedStoredAttachmentJsonDegradesToAnEmptyListInsteadOfFailingTheList() {
        Fixture fixture = new Fixture();
        NotificationItemVO banner = NotificationItemVO.builder().id(2L).attachments("{broken").build();
        when(fixture.notificationMapper.selectChannelItems(42L, NotificationChannel.BANNER, null, 5))
                .thenReturn(List.of(banner));

        List<NotificationItemVO> items = fixture.service.listMyBanners(42L, 5);

        assertTrue(items.getFirst().getAttachmentList().isEmpty());
    }

    @Test
    void visibilityCheckDelegatesToTheDatabaseAudienceRule() {
        Fixture fixture = new Fixture();
        when(fixture.notificationMapper.countVisibleNotification(101L, 42L)).thenReturn(1L);

        assertTrue(fixture.service.isVisibleTo(notification(101L, 1), 42L));
        assertFalse(fixture.service.isVisibleTo(notification(101L, 1), null));
    }

    @Test
    void summaryFallsBackToStrippedContentAndExplicitSummaryWins() {
        Fixture derived = new Fixture();
        AddSystemNotificationDTO withoutSummary = emailAwareDto();
        withoutSummary.setContent("<p>今晚 <b>22:00</b> 起滚动发布</p>");
        derived.service.createNotification(withoutSummary);
        assertEquals("今晚 22:00 起滚动发布", derived.service.savedEntity.getSummary());

        Fixture truncated = new Fixture();
        AddSystemNotificationDTO longContent = emailAwareDto();
        longContent.setContent("x".repeat(200));
        truncated.service.createNotification(longContent);
        assertEquals(120, truncated.service.savedEntity.getSummary().length());

        Fixture explicit = new Fixture();
        AddSystemNotificationDTO withSummary = emailAwareDto();
        withSummary.setSummary("  自定义摘要  ");
        explicit.service.createNotification(withSummary);
        assertEquals("自定义摘要", explicit.service.savedEntity.getSummary());
    }

    @Test
    void invalidLinkAndPriorityAreRejectedBeforeAnythingIsSaved() {
        Fixture fixture = new Fixture();
        AddSystemNotificationDTO badLink = emailAwareDto();
        badLink.setLink("ftp://files.example.com/a.pdf");
        assertThrows(BusinessException.class, () -> fixture.service.createNotification(badLink));

        AddSystemNotificationDTO badPriority = emailAwareDto();
        badPriority.setPriority("WHENEVER");
        assertThrows(BusinessException.class, () -> fixture.service.createNotification(badPriority));
        assertNull(fixture.service.savedEntity);
    }

    // ==================== fixtures ====================

    private static String format(LocalDateTime time) {
        return time.format(TIME_FORMAT);
    }

    private static AddSystemNotificationDTO emailAwareDto() {
        AddSystemNotificationDTO dto = new AddSystemNotificationDTO();
        dto.setTitle("系统升级公告");
        dto.setContent("<p>今晚 22:00 起滚动发布</p>");
        dto.setPriority("NORMAL");
        dto.setTargetRules(List.of(NotificationTargetRuleDTO.builder()
                .mode("INCLUDE")
                .targetType("ALL")
                .ids(List.of())
                .build()));
        return dto;
    }

    private static UpdateSystemNotificationDTO updateDto(int status) {
        UpdateSystemNotificationDTO dto = new UpdateSystemNotificationDTO();
        dto.setTitle("系统升级公告");
        dto.setContent("<p>今晚 22:00 起滚动发布</p>");
        dto.setPriority("NORMAL");
        dto.setTargetRules(List.of(NotificationTargetRuleDTO.builder()
                .mode("INCLUDE")
                .targetType("ALL")
                .ids(List.of())
                .build()));
        dto.setStatus(status);
        return dto;
    }

    private static QuerySystemNotificationDTO query(String targetType) {
        QuerySystemNotificationDTO dto = new QuerySystemNotificationDTO();
        dto.setTargetType(targetType);
        return dto;
    }

    private static SystemNotification notification(Long id, int status) {
        SystemNotification notification = new SystemNotification();
        notification.setId(id);
        notification.setTitle("通知-" + id);
        notification.setStatus(status);
        notification.setPriority("NORMAL");
        notification.setDeliverChannels("BOARD");
        notification.setRemindChannels("INAPP");
        notification.setCreateTime(LocalDateTime.of(2026, 8, 1, 9, 0));
        return notification;
    }

    private static Page<SystemNotification> pageOf(SystemNotification... records) {
        Page<SystemNotification> page = new Page<>(1, 10);
        page.setRecords(List.of(records));
        page.setTotalRow(records.length);
        return page;
    }

    private static SystemUsers user(Long id, int status) {
        SystemUsers user = new SystemUsers();
        user.setId(id);
        user.setStatus(status);
        return user;
    }

    private static SystemRole role(Long id, int status) {
        SystemRole role = new SystemRole();
        role.setId(id);
        role.setStatus(status);
        return role;
    }

    private static String normalizedSql(QueryWrapper wrapper) {
        return wrapper.toSQL().replace("`", "").replaceAll("\\s+", " ").toLowerCase();
    }

    private static final class RecordingReminderSender implements NotificationReminderSender {
        private final String channel;
        private final List<SystemNotification> sent = new ArrayList<>();

        private RecordingReminderSender(String channel) {
            this.channel = channel;
        }

        @Override
        public String channel() {
            return this.channel;
        }

        @Override
        public void remind(SystemNotification notification) {
            this.sent.add(notification);
        }
    }

    private static final class Fixture {
        private final SystemNotificationMapper notificationMapper = mock(SystemNotificationMapper.class);
        private final SystemNotificationTargetMapper targetMapper = mock(SystemNotificationTargetMapper.class);
        private final SystemRoleService roleService = mock(SystemRoleService.class);
        private final SystemUsersService usersService = mock(SystemUsersService.class);
        private final RecordingReminderSender inApp = new RecordingReminderSender("INAPP");
        private final CapturingNotificationService service;

        private Fixture() {
            this.service = new CapturingNotificationService(notificationMapper, targetMapper,
                    roleService, usersService, List.of(inApp));
        }
    }

    /**
     * 隔离持久层：捕获写入实体与近期分页条件，行为与真实实现保持一致。
     */
    private static final class CapturingNotificationService extends SystemNotificationServiceImpl {
        private SystemNotification savedEntity;
        private SystemNotification existing;
        private boolean saveResult = true;
        private boolean updateResult = true;
        private boolean removeResult = true;
        private Page<SystemNotification> pageResult;
        private List<List<SystemNotification>> listBatches = List.of();
        private int listIndex;
        private final List<QueryWrapper> pageQueries = new ArrayList<>();
        private final List<Integer> updatedStatuses = new ArrayList<>();

        private CapturingNotificationService(SystemNotificationMapper notificationMapper,
                                             SystemNotificationTargetMapper targetMapper,
                                             SystemRoleService roleService,
                                             SystemUsersService usersService,
                                             List<NotificationReminderSender> reminderSenders) {
            super(notificationMapper, targetMapper, roleService, usersService, reminderSenders);
        }

        @Override
        public boolean save(SystemNotification entity) {
            this.savedEntity = entity;
            if (entity.getId() == null) {
                entity.setId(100L);
            }
            return this.saveResult;
        }

        @Override
        public boolean updateById(SystemNotification entity) {
            if (entity.getStatus() != null) {
                this.updatedStatuses.add(entity.getStatus());
            }
            return this.updateResult;
        }

        @Override
        public boolean removeById(Serializable id) {
            return this.removeResult;
        }

        @Override
        public SystemNotification getById(Serializable id) {
            return this.existing;
        }

        @Override
        public Page<SystemNotification> page(Page<SystemNotification> page, QueryWrapper queryWrapper) {
            this.pageQueries.add(queryWrapper);
            return this.pageResult;
        }

        @Override
        public List<SystemNotification> list(QueryWrapper queryWrapper) {
            if (this.listBatches.isEmpty()) {
                return List.of();
            }
            List<SystemNotification> batch = this.listBatches.get(Math.min(this.listIndex, this.listBatches.size() - 1));
            this.listIndex++;
            return batch;
        }

        private List<Integer> writtenStatuses() {
            return this.updatedStatuses;
        }
    }
}
