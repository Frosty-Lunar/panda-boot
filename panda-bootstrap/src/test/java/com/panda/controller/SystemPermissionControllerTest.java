package com.panda.controller;

import com.panda.system.interfaces.web.SystemPermissionController;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.junit.jupiter.api.Test;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.RequestParam;

import java.lang.reflect.Method;
import java.lang.reflect.Parameter;

import static org.junit.jupiter.api.Assertions.assertNotNull;

class SystemPermissionControllerTest {

    @Test
    void queryRoleMenusBindsAndValidatesRoleId() throws Exception {
        assertNotNull(SystemPermissionController.class.getAnnotation(Validated.class));
        Method method = SystemPermissionController.class.getDeclaredMethod("queryRoleMenus", Long.class);
        Parameter roleId = method.getParameters()[0];

        assertNotNull(roleId.getAnnotation(RequestParam.class));
        assertNotNull(roleId.getAnnotation(NotNull.class));
        assertNotNull(roleId.getAnnotation(Positive.class));
    }
}