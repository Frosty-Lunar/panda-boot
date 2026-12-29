package com.panda.controller.dashboard;

import com.panda.system.interfaces.web.dashboard.DashboardController;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import cn.dev33.satoken.annotation.SaCheckPermission;
import org.junit.jupiter.api.Test;

class DashboardControllerTest {

    @Test
    void analysisEndpointRequiresDedicatedDashboardPermission() throws NoSuchMethodException {
        SaCheckPermission permission = DashboardController.class
                .getMethod("getAnalysisData")
                .getAnnotation(SaCheckPermission.class);

        assertNotNull(permission);
        assertEquals("dashboard:analysis:query", permission.value()[0]);
    }
}
