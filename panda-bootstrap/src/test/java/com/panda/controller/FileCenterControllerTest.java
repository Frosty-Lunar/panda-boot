package com.panda.controller;

import com.panda.file.domain.dto.filecenter.FileCenterListObjectsDTO;
import com.panda.file.interfaces.web.FileCenterController;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.panda.api.log.ApiLog;
import com.panda.common.constant.PermissionConstants;
import com.panda.file.domain.dto.filecenter.FileCenterObjectRequestDTO;
import com.panda.file.application.service.FileCenterService;
import com.panda.file.application.storage.FileCenterStreamResource;
import com.panda.file.domain.storage.ObjectStorageRuntimeConfig;
import com.panda.file.application.port.StorageProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FileCenterControllerTest {

    @Mock
    private FileCenterService fileCenterService;

    @Mock
    private StorageProvider storageProvider;

    private FileCenterController controller;

    @BeforeEach
    void setUp() {
        controller = new FileCenterController(fileCenterService);
    }

    @Test
    void exposesTheSystemRouteAndSeparatePermissionsWithoutAuditingResponseBodies() throws Exception {
        RequestMapping mapping = FileCenterController.class.getAnnotation(RequestMapping.class);
        assertNotNull(mapping);
        assertEquals("/system/file-center", mapping.value()[0]);

        assertEndpointPolicy("listStorages", PermissionConstants.SYSTEM_FILE_CENTER_QUERY);
        assertEndpointPolicy("listObjects", PermissionConstants.SYSTEM_FILE_CENTER_QUERY,
                com.panda.file.domain.dto.filecenter.FileCenterListObjectsDTO.class);
        assertEndpointPolicy("preview", PermissionConstants.SYSTEM_FILE_CENTER_PREVIEW,
                FileCenterObjectRequestDTO.class);
        assertEndpointPolicy("download", PermissionConstants.SYSTEM_FILE_CENTER_DOWNLOAD,
                FileCenterObjectRequestDTO.class);
    }

    @Test
    void previewUsesInlinePrivateNoStoreAndNoSniffHeaders() {
        FileCenterObjectRequestDTO request = FileCenterObjectRequestDTO.builder()
                .storageConfigId(7L)
                .objectKey("目录/a b%?#\\报告.pdf")
                .build();
        FileCenterStreamResource resource = new FileCenterStreamResource(
                ObjectStorageRuntimeConfig.builder().id(7L).build(),
                storageProvider,
                request.getObjectKey(),
                "报告.pdf",
                42L,
                "application/pdf");
        when(fileCenterService.preparePreview(request)).thenReturn(resource);

        ResponseEntity<StreamingResponseBody> response = controller.preview(request);

        assertEquals(42L, response.getHeaders().getContentLength());
        assertEquals("application/pdf", response.getHeaders().getContentType().toString());
        assertTrue(response.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION).startsWith("inline"));
        assertEquals("nosniff", response.getHeaders().getFirst("X-Content-Type-Options"));
        String cacheControl = response.getHeaders().getCacheControl();
        assertTrue(cacheControl.contains("no-store"));
        assertTrue(cacheControl.contains("private"));
    }

    private static void assertEndpointPolicy(String methodName, String permission, Class<?>... parameterTypes)
            throws Exception {
        Method method = FileCenterController.class.getDeclaredMethod(methodName, parameterTypes);
        SaCheckPermission permissionCheck = method.getAnnotation(SaCheckPermission.class);
        ApiLog apiLog = method.getAnnotation(ApiLog.class);
        assertNotNull(permissionCheck);
        assertEquals(permission, permissionCheck.value()[0]);
        assertNotNull(apiLog);
        assertFalse(apiLog.recordResponseBody());
    }
}
