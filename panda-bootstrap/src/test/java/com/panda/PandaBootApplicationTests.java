package com.panda;

import com.panda.file.storage.s3.S3CompatibleStorageProvider;
import com.panda.system.security.permission.StpInterfaceImpl;
import com.panda.file.storage.local.LocalFilesystemStorageProvider;
import com.panda.file.storage.ObjectStorageRuntimeConfig;
import com.panda.file.storage.StorageProviderRegistry;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "db-scheduler.enabled=false"
})
class PandaBootApplicationTests {
    @Autowired
    private RequestMappingHandlerMapping requestMappingHandlerMapping;

    @Autowired
    private StpInterfaceImpl stpInterface;

    @Autowired
    private StorageProviderRegistry storageProviderRegistry;

    @Test
    void contextLoads() {
    }

    @Test
    void bootstrapRegistersStoragePluginsPresentOnClasspath() {
        assertInstanceOf(LocalFilesystemStorageProvider.class,
                storageProviderRegistry.require(ObjectStorageRuntimeConfig.STORAGE_TYPE_LOCAL_FILESYSTEM));

        String s3ProviderClass = "com.panda.file.storage.s3.S3CompatibleStorageProvider";
        boolean s3PluginPresent = getClass().getClassLoader()
                .getResource(s3ProviderClass.replace('.', '/') + ".class") != null;
        assertEquals(s3PluginPresent,
                storageProviderRegistry.supports(ObjectStorageRuntimeConfig.STORAGE_TYPE_S3_COMPATIBLE));
        if (s3PluginPresent) {
            assertEquals(s3ProviderClass, storageProviderRegistry
                    .require(ObjectStorageRuntimeConfig.STORAGE_TYPE_S3_COMPATIBLE).getClass().getName());
        }
    }

    @Test
    void removedEndpointsAreAbsentAndSystemPermissionAdapterIsDiscovered() {
        assertFalse(requestMappingHandlerMapping.getHandlerMethods().keySet().stream()
                .anyMatch(mapping -> mapping.getPatternValues().contains("/base/health")));
        assertFalse(requestMappingHandlerMapping.getHandlerMethods().keySet().stream()
                .anyMatch(mapping -> mapping.getPatternValues().contains("/admin/auth/register")));
        assertFalse(requestMappingHandlerMapping.getHandlerMethods().keySet().stream()
                .anyMatch(mapping -> mapping.getPatternValues().contains("/user/auth/send-reset-code")));
        assertFalse(requestMappingHandlerMapping.getHandlerMethods().keySet().stream()
                .anyMatch(mapping -> mapping.getPatternValues().contains("/user/auth/reset-password")));
        assertNotNull(stpInterface);
    }

}
