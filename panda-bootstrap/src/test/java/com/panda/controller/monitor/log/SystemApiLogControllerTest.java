package com.panda.controller.monitor.log;

import com.panda.log.controller.monitor.log.SystemApiLogController;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.panda.common.constant.PermissionConstants;
import java.lang.reflect.Method;
import java.util.Map;
import org.junit.jupiter.api.Test;

class SystemApiLogControllerTest {

    @Test
    void apiLogEndpointsUseTheDeclaredPermissionConstants() {
        Map<String, String> expectedPermissions = Map.of(
                "getApiLogPage", PermissionConstants.MONITOR_API_LOG_PAGE,
                "getApiLogDetail", PermissionConstants.MONITOR_API_LOG_DETAIL,
                "deleteApiLog", PermissionConstants.MONITOR_API_LOG_DELETE,
                "deleteApiLogBatch", PermissionConstants.MONITOR_API_LOG_BATCH_DELETE,
                "clearApiLog", PermissionConstants.MONITOR_API_LOG_CLEAR,
                "exportApiLog", PermissionConstants.MONITOR_API_LOG_EXPORT,
                "cleanExpiredLogs", PermissionConstants.MONITOR_API_LOG_CLEAN_EXPIRED,
                "getApiLogStats", PermissionConstants.MONITOR_API_LOG_STATS
        );

        for (Method method : SystemApiLogController.class.getDeclaredMethods()) {
            String expectedPermission = expectedPermissions.get(method.getName());
            if (expectedPermission == null) {
                continue;
            }
            SaCheckPermission permission = method.getAnnotation(SaCheckPermission.class);
            assertNotNull(permission, method.getName() + " must declare a permission");
            assertEquals(expectedPermission, permission.value()[0], method.getName());
        }
        assertEquals(8, expectedPermissions.size());
    }
}
