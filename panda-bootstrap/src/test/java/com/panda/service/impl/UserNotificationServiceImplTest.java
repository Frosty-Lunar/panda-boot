package com.panda.service.impl;

import com.panda.system.application.service.impl.UserNotificationServiceImpl;
import com.panda.common.constant.CommonConstant;
import com.panda.common.entity.PageResult;
import com.panda.system.domain.dto.notification.PageMyNotificationDTO;
import com.panda.system.domain.entity.SystemNotification;
import com.panda.system.domain.entity.SystemUserNotification;
import com.panda.common.exception.BusinessException;
import com.panda.system.domain.vo.notification.MyNotificationStatsVO;
import com.panda.system.domain.vo.notification.NotificationItemVO;
import com.panda.system.domain.repository.SystemNotificationRepository;
import com.panda.system.domain.repository.SystemUserNotificationRepository;
import com.panda.system.application.service.SystemNotificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static com.panda.common.constant.CommonConstant.MAX_BATCH_OPERATION_SIZE;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserNotificationServiceImplTest {

    private static final Long USER_ID = 42L;

    @Mock
    private SystemNotificationService systemNotificationService;
    @Mock
    private SystemNotificationRepository systemNotificationRepository;
    @Mock
    private SystemUserNotificationRepository systemUserNotificationRepository;

    private UserNotificationServiceImpl userNotificationService;

    @BeforeEach
    void setUp() {
        userNotificationService = new UserNotificationServiceImpl(
                systemNotificationService, systemNotificationRepository, systemUserNotificationRepository);
    }

    @Test
    void listUsesDatabaseReadFilterAndBoundsUnlimitedRequests() {
        NotificationItemVO item = NotificationItemVO.builder()
                .id(101L)
                .title("未读公告")
                .isRead(false)
                .build();
        when(systemNotificationRepository.selectVisibleItems(
                USER_ID, Boolean.FALSE, null, null, null, 20))
                .thenReturn(List.of(item));

        List<NotificationItemVO> result = userNotificationService.listMyNotifications(
                USER_ID, true, -1);

        assertEquals(List.of("未读公告"), result.stream().map(NotificationItemVO::getTitle).toList());
        assertFalse(result.getFirst().getIsRead());
        verify(systemNotificationRepository).selectVisibleItems(
                USER_ID, Boolean.FALSE, null, null, null, 20);
    }

    @Test
    void pagePushesFiltersReadStateAndPaginationToDatabase() {
        PageMyNotificationDTO dto = PageMyNotificationDTO.builder()
                .pageNo(2)
                .pageSize(10)
                .priority("NORMAL")
                .isRead(false)
                .build();
        when(systemNotificationRepository.countVisibleItems(
                USER_ID, Boolean.FALSE, "NORMAL", null))
                .thenReturn(25L);
        when(systemNotificationRepository.selectVisibleItems(
                USER_ID, Boolean.FALSE, "NORMAL", null, 10, 10))
                .thenReturn(List.of(NotificationItemVO.builder().id(101L).isRead(false).build()));

        PageResult<NotificationItemVO> result = userNotificationService.pageMyNotifications(
                USER_ID, dto);

        assertEquals(25L, result.getTotal());
        assertEquals(1, result.getRecords().size());
        verify(systemNotificationRepository).selectVisibleItems(
                USER_ID, Boolean.FALSE, "NORMAL", null, 10, 10);
    }

    @Test
    void statsUseDatabaseUnreadCount() {
        when(systemNotificationRepository.countVisibleItems(
                USER_ID, Boolean.FALSE, null, null)).thenReturn(3L);

        MyNotificationStatsVO stats = userNotificationService.getMyStats(USER_ID);

        assertEquals(3L, stats.getUnreadCount());
    }


    @Test
    void markAllAsReadProcessesVisibleNotificationsInBoundedBatches() {
        List<Long> firstBatch = java.util.stream.LongStream.rangeClosed(1, MAX_BATCH_OPERATION_SIZE)
                .boxed()
                .toList();
        when(systemNotificationRepository.selectVisibleIds(
                USER_ID, Boolean.FALSE, MAX_BATCH_OPERATION_SIZE))
                .thenReturn(firstBatch, List.of());

        userNotificationService.markAllAsRead(USER_ID);

        verify(systemUserNotificationRepository).upsertReadStates(
                org.mockito.ArgumentMatchers.<List<SystemUserNotification>>argThat(
                        states -> states.size() == MAX_BATCH_OPERATION_SIZE));
        verify(systemNotificationRepository, times(2)).selectVisibleIds(
                USER_ID, Boolean.FALSE, MAX_BATCH_OPERATION_SIZE);
    }

    @Test
    void markAsReadStoresOnlyTheBackendAccountAndNotificationIdentity() {
        SystemNotification notification = SystemNotification.builder().id(101L).build();
        when(systemNotificationRepository.findById(101L)).thenReturn(notification);
        when(systemNotificationService.isVisibleTo(notification, USER_ID)).thenReturn(true);

        userNotificationService.markAsRead(USER_ID, 101L);

        verify(systemUserNotificationRepository).upsertReadStates(
                org.mockito.ArgumentMatchers.<List<SystemUserNotification>>argThat(states -> {
                    assertEquals(1, states.size());
                    SystemUserNotification state = states.getFirst();
                    assertEquals(USER_ID, state.getUserId());
                    assertEquals(101L, state.getNotificationId());
                    assertNotNull(state.getId());
                    assertNotNull(state.getReadTime());
                    assertNull(state.getRemovedTime());
                    return true;
                }));
    }

    @Test
    void acknowledgeReceiptStoresBothReadAndReceiptTimeForReceiptLevelAnnouncements() {
        SystemNotification notification = SystemNotification.builder()
                .id(101L)
                .readRequired(2)
                .build();
        when(systemNotificationRepository.findById(101L)).thenReturn(notification);
        when(systemNotificationService.isVisibleTo(notification, USER_ID)).thenReturn(true);

        userNotificationService.acknowledgeReceipt(USER_ID, 101L);

        verify(systemUserNotificationRepository).upsertReceiptStates(
                org.mockito.ArgumentMatchers.<List<SystemUserNotification>>argThat(states -> {
                    assertEquals(1, states.size());
                    SystemUserNotification state = states.getFirst();
                    assertEquals(USER_ID, state.getUserId());
                    assertEquals(101L, state.getNotificationId());
                    assertNotNull(state.getId());
                    assertNotNull(state.getReadTime());
                    assertNotNull(state.getReceiptTime());
                    return true;
                }));
    }

    @Test
    void acknowledgeReceiptRejectsAnnouncementsWithoutReceiptRequirement() {
        SystemNotification readOnly = SystemNotification.builder()
                .id(101L)
                .readRequired(1)
                .build();
        when(systemNotificationRepository.findById(101L)).thenReturn(readOnly);
        when(systemNotificationService.isVisibleTo(readOnly, USER_ID)).thenReturn(true);

        assertThrows(BusinessException.class, () -> userNotificationService.acknowledgeReceipt(USER_ID, 101L));
        verifyNoInteractions(systemUserNotificationRepository);
    }

    @Test
    void acknowledgeReceiptRequiresVisibilityAndReceiver() {
        SystemNotification invisible = SystemNotification.builder()
                .id(101L)
                .readRequired(2)
                .build();
        when(systemNotificationRepository.findById(101L)).thenReturn(invisible);
        when(systemNotificationService.isVisibleTo(invisible, USER_ID)).thenReturn(false);

        assertThrows(BusinessException.class, () -> userNotificationService.acknowledgeReceipt(USER_ID, 101L));
        assertThrows(BusinessException.class, () -> userNotificationService.acknowledgeReceipt(null, 101L));
        verifyNoInteractions(systemUserNotificationRepository);
    }

    @Test
    void invisibleNotificationCannotBeReadOrRemoved() {
        SystemNotification notification = SystemNotification.builder().id(101L).build();
        when(systemNotificationRepository.findById(101L)).thenReturn(notification);
        when(systemNotificationService.isVisibleTo(notification, USER_ID)).thenReturn(false);

        assertThrows(BusinessException.class, () -> userNotificationService.markAsRead(USER_ID, 101L));
        assertThrows(BusinessException.class, () -> userNotificationService.removeNotification(USER_ID, 101L));

        verifyNoInteractions(systemUserNotificationRepository);
    }

    @Test
    void receiverIsRequiredBeforeQueryingOrWritingStates() {
        assertThrows(BusinessException.class, () -> userNotificationService.countMyUnread(null));
        assertThrows(BusinessException.class, () -> userNotificationService.markAllAsRead(null));
        assertThrows(BusinessException.class, () -> userNotificationService.clearAll(null));

        verifyNoInteractions(systemNotificationRepository, systemUserNotificationRepository);
    }

    @Test
    void clearAllProcessesOnlyTheBoundedFinalBatch() {
        when(systemNotificationRepository.selectVisibleIds(
                USER_ID, null, MAX_BATCH_OPERATION_SIZE))
                .thenReturn(List.of(1L, 2L));

        userNotificationService.clearAll(USER_ID);

        verify(systemUserNotificationRepository).upsertRemovedStates(
                org.mockito.ArgumentMatchers.<List<SystemUserNotification>>argThat(states -> states.size() == 2));
        verify(systemNotificationRepository, times(1)).selectVisibleIds(
                USER_ID, null, MAX_BATCH_OPERATION_SIZE);
    }

}
