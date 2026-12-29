package com.panda.controller;

import com.panda.system.interfaces.web.SystemUserController;
import com.panda.system.domain.dto.user.QuerySystemUserDTO;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Test;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SystemUserControllerExportTest {

    @Test
    void exportsWithAJsonRequestBodySoAdvancedConditionsAreNotLost() throws Exception {
        Method method = SystemUserController.class.getMethod(
                "exportUsers", HttpServletResponse.class, QuerySystemUserDTO.class);
        PostMapping mapping = method.getAnnotation(PostMapping.class);
        assertNotNull(mapping);
        assertArrayEquals(new String[]{"/export"}, mapping.value());
        assertTrue(method.getParameters()[1].isAnnotationPresent(RequestBody.class));
    }
}
