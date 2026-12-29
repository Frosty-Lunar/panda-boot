package com.panda.common.handler;

import com.panda.common.handler.GlobalExceptionHandler;
import com.panda.common.result.CommonResultCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Controller;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class GlobalExceptionHandlerMvcTest {

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new MissingResourceController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void resolvesNoResourceFoundExceptionToHttp404BeforeTheGenericExceptionHandler() throws Exception {
        mockMvc.perform(get("/missing-static-resource"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(CommonResultCode.NOT_FOUND.getCode()))
                .andExpect(jsonPath("$.message").value(CommonResultCode.NOT_FOUND.getMessage()));
    }

    @Controller
    private static final class MissingResourceController {

        @GetMapping("/missing-static-resource")
        void missingStaticResource() throws NoResourceFoundException {
            throw new NoResourceFoundException(
                    HttpMethod.GET, "/missing-static-resource", "missing-static-resource");
        }
    }
}
