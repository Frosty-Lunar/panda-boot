package com.panda.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.panda.system.interfaces.web.auth.SystemAuthController;
import com.panda.system.interfaces.web.auth.SystemUiPreferenceController;
import com.panda.system.interfaces.web.auth.SystemUserViewTemplateController;
import com.panda.system.interfaces.web.auth.SystemViewColumnMetaController;
import com.panda.system.interfaces.web.dashboard.DashboardController;
import com.panda.log.interfaces.web.AuditLogController;
import com.panda.system.interfaces.web.monitor.CacheMonitorController;
import com.panda.log.interfaces.web.SystemApiLogController;
import com.panda.log.interfaces.web.SystemLoginLogController;
import com.panda.system.interfaces.web.monitor.SystemMonitorController;
import com.panda.system.interfaces.web.monitor.SystemOnlineUserController;
import com.panda.file.interfaces.web.FileCenterController;
import com.panda.file.interfaces.web.FileUploadController;
import com.panda.system.interfaces.web.SystemDictItemController;
import com.panda.system.interfaces.web.SystemDictTypeController;
import com.panda.job.interfaces.web.SystemJobController;
import com.panda.system.interfaces.web.SystemMenuController;
import com.panda.system.interfaces.web.SystemNotificationController;
import com.panda.file.interfaces.web.SystemOssConfigController;
import com.panda.system.interfaces.web.SystemPermissionController;
import com.panda.system.interfaces.web.SystemRoleController;
import com.panda.system.interfaces.web.SystemUserController;
import com.panda.security.auth.StpSystem;
import org.junit.jupiter.api.Test;
import org.springframework.web.bind.annotation.GetMapping;
import com.panda.system.domain.dto.user.QuerySystemUserDTO;
import org.springframework.web.bind.annotation.RequestMapping;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SystemControllerRouteTest {

    private static final Map<Class<?>, String> ROUTES = Map.ofEntries(
            Map.entry(SystemAuthController.class, "/system/auth"),
            Map.entry(SystemUiPreferenceController.class, "/system/auth/preferences"),
            Map.entry(SystemUserViewTemplateController.class, "/system/view-templates"),
            Map.entry(SystemViewColumnMetaController.class, "/system/view-columns"),
            Map.entry(DashboardController.class, "/system/dashboard"),
            Map.entry(AuditLogController.class, "/system/monitor/audit-log"),
            Map.entry(CacheMonitorController.class, "/system/monitor/cache"),
            Map.entry(SystemApiLogController.class, "/system/monitor/api-log"),
            Map.entry(SystemLoginLogController.class, "/system/monitor/login-log"),
            Map.entry(SystemMonitorController.class, "/system/monitor/system"),
            Map.entry(SystemOnlineUserController.class, "/system/monitor/online-session"),
            Map.entry(FileCenterController.class, "/system/file-center"),
            Map.entry(FileUploadController.class, "/system/file"),
            Map.entry(SystemDictItemController.class, "/system/dict-item"),
            Map.entry(SystemDictTypeController.class, "/system/dict-type"),
            Map.entry(SystemJobController.class, "/system/job"),
            Map.entry(SystemMenuController.class, "/system/menu"),
            Map.entry(SystemNotificationController.class, "/system/notification"),
            Map.entry(SystemOssConfigController.class, "/system/oss-config"),
            Map.entry(SystemPermissionController.class, "/system/permission"),
            Map.entry(SystemRoleController.class, "/system/role"),
            Map.entry(SystemUserController.class, "/system/users")
    );

    @Test
    void backendControllersExposeOnlyTheirCanonicalSystemRoute() {
        ROUTES.forEach((controller, expectedRoute) -> {
            assertTrue(
                    java.util.List.of("com.panda.system.interfaces.web", "com.panda.file.interfaces.web",
                            "com.panda.job.interfaces.web", "com.panda.log.interfaces.web").stream()
                            .anyMatch(prefix -> controller.getPackageName().equals(prefix)
                                    || controller.getPackageName().startsWith(prefix + ".")));
            RequestMapping mapping = controller.getAnnotation(RequestMapping.class);
            assertNotNull(mapping, controller.getSimpleName());
            assertArrayEquals(new String[]{expectedRoute}, mapping.value(), controller.getSimpleName());
            assertEquals(0, mapping.path().length, controller.getSimpleName() + " must not add route aliases");
        });
    }

    @Test
    void userFilterMetadataRequiresTheSamePermissionAsUserPagination() throws NoSuchMethodException {
        var metadata = SystemUserController.class.getMethod("filterFields");
        var page = SystemUserController.class.getMethod("pageUsers", QuerySystemUserDTO.class);
        assertArrayEquals(new String[]{"/filter-fields"}, metadata.getAnnotation(GetMapping.class).value());
        assertEquals(page.getAnnotation(SaCheckPermission.class), metadata.getAnnotation(SaCheckPermission.class));
    }

    @Test
    void backendPermissionAnnotationsUseOnlyTheSystemLoginContext() {
        ROUTES.keySet().forEach(controller -> {
            SaCheckPermission classPermission = controller.getAnnotation(SaCheckPermission.class);
            if (classPermission != null) {
                assertEquals(StpSystem.LOGIN_TYPE, classPermission.type(), controller.getSimpleName());
            }
            for (var method : controller.getDeclaredMethods()) {
                SaCheckPermission permission = method.getAnnotation(SaCheckPermission.class);
                if (permission != null) {
                    assertEquals(StpSystem.LOGIN_TYPE, permission.type(),
                            controller.getSimpleName() + "." + method.getName());
                }
            }
        });
    }
}
