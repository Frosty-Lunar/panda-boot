package com.panda.controller;

import com.panda.system.interfaces.web.SystemNotificationController;
import com.panda.system.domain.dto.notification.PageMyNotificationDTO;
import com.panda.security.auth.StpSystem;
import com.panda.system.application.service.SystemNotificationService;
import com.panda.system.application.service.SystemRoleService;
import com.panda.system.application.service.UserNotificationService;
import org.junit.jupiter.api.Test;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;

import java.lang.reflect.Method;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;

class SystemNotificationControllerTest {

    @Test
    void retainsAllBackendInboxRoutes() {
        Map<String, String> expectedPaths = Map.of(
                "listNotifications", "/my/list",
                "pageMyNotifications", "/my/page",
                "unreadCount", "/my/unread-count",
                "myStats", "/my/stats",
                "markAsRead", "/my/{id}/read",
                "acknowledgeReceipt", "/my/{id}/receipt",
                "markAllAsRead", "/my/read-all",
                "removeNotification", "/my/{id}/remove",
                "clearAll", "/my/clear",
                "getReceiptStats", "/{id}/receipt-stats"
        );
        int checked = 0;
        for (Method method : SystemNotificationController.class.getDeclaredMethods()) {
            String path = expectedPaths.get(method.getName());
            if (path == null) {
                continue;
            }
            GetMapping getMapping = method.getAnnotation(GetMapping.class);
            PostMapping postMapping = method.getAnnotation(PostMapping.class);
            assertArrayEquals(new String[]{path}, getMapping != null ? getMapping.value() : postMapping.value());
            checked++;
        }
        assertEquals(expectedPaths.size(), checked);
    }

    @Test
    void personalInboxUsesOnlyTheAuthenticatedSystemUser() {
        UserNotificationService inbox = mock(UserNotificationService.class);
        SystemRoleService roles = mock(SystemRoleService.class);
        SystemNotificationController controller = new SystemNotificationController(
                mock(SystemNotificationService.class), inbox, roles);
        PageMyNotificationDTO page = new PageMyNotificationDTO();

        try (var system = mockStatic(StpSystem.class)) {
            system.when(StpSystem::getLoginIdAsLong).thenReturn(42L);
            controller.listNotifications(true, 20);
            controller.pageMyNotifications(page);
            controller.unreadCount();
            controller.myStats();
            controller.markAsRead(7L);
            controller.acknowledgeReceipt(7L);
            controller.markAllAsRead();
            controller.removeNotification(7L);
            controller.clearAll();
        }

        verify(inbox).listMyNotifications(42L, true, 20);
        verify(inbox).pageMyNotifications(42L, page);
        verify(inbox).countMyUnread(42L);
        verify(inbox).getMyStats(42L);
        verify(inbox).markAsRead(42L, 7L);
        verify(inbox).acknowledgeReceipt(42L, 7L);
        verify(inbox).markAllAsRead(42L);
        verify(inbox).removeNotification(42L, 7L);
        verify(inbox).clearAll(42L);
        verifyNoMoreInteractions(inbox, roles);
    }

    @Test
    void receiptStatsDelegatesToTheNotificationService() {
        SystemNotificationService notifications = mock(SystemNotificationService.class);
        SystemNotificationController controller = new SystemNotificationController(
                notifications, mock(UserNotificationService.class), mock(SystemRoleService.class));

        controller.getReceiptStats(5L);

        verify(notifications).getReceiptStats(5L);
        verifyNoMoreInteractions(notifications);
    }

    @Test
    void targetRolesDoesNotAcceptOrFilterByLoginDomain() throws Exception {
        SystemRoleService roles = mock(SystemRoleService.class);
        SystemNotificationController controller = new SystemNotificationController(
                mock(SystemNotificationService.class), mock(UserNotificationService.class), roles);

        assertEquals(0, SystemNotificationController.class.getDeclaredMethod("listTargetRoles").getParameterCount());
        controller.listTargetRoles();

        verify(roles).getAllSystemRole();
        verifyNoMoreInteractions(roles);
    }
}
