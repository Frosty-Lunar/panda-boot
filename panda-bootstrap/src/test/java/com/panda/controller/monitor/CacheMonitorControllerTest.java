package com.panda.controller.monitor;

import com.panda.system.interfaces.web.monitor.CacheMonitorController;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.panda.common.constant.PermissionConstants;
import java.lang.reflect.Method;
import java.util.Map;
import org.junit.jupiter.api.Test;

class CacheMonitorControllerTest {

    @Test
    void cacheEndpointsUseThePersistedFineGrainedPermissions() throws NoSuchMethodException {
        Map<String, String> expectedPermissions = Map.of(
                "getCacheOverview", PermissionConstants.MONITOR_CACHE_OVERVIEW,
                "getCacheStats", PermissionConstants.MONITOR_CACHE_STATS,
                "getCacheConfig", PermissionConstants.MONITOR_CACHE_CONFIG,
                "getCacheHealth", PermissionConstants.MONITOR_CACHE_HEALTH,
                "getKeysByPattern", PermissionConstants.MONITOR_CACHE_QUERY,
                "getKeyDetail", PermissionConstants.MONITOR_CACHE_QUERY,
                "clearCache", PermissionConstants.MONITOR_CACHE_CLEAR,
                "clearByPattern", PermissionConstants.MONITOR_CACHE_CLEAR,
                "deleteKeys", PermissionConstants.MONITOR_CACHE_CLEAR,
                "clearAllCache", PermissionConstants.MONITOR_CACHE_CLEAR_ALL
        );

        for (Method method : CacheMonitorController.class.getDeclaredMethods()) {
            String expectedPermission = expectedPermissions.get(method.getName());
            if (expectedPermission == null) {
                continue;
            }
            SaCheckPermission permission = method.getAnnotation(SaCheckPermission.class);
            assertNotNull(permission, method.getName() + " must declare a permission");
            assertEquals(expectedPermission, permission.value()[0], method.getName());
        }
        assertEquals(10, expectedPermissions.size());
    }
}
