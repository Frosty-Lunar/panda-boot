package com.panda.migration;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertTrue;

class FileCenterPermissionMigrationTest {

    private static final String MIGRATION =
            "db/migration/V20260809_002__repair_file_center_query_permission.sql";

    @Test
    void queryPermissionIsMovedFromThePageToAnAuthorizedPermissionNode() throws IOException {
        String sql = readMigration();

        assertTrue(sql.contains("UPDATE `system_menu`"));
        assertTrue(sql.contains("SET `permission` = ''"));
        assertTrue(sql.contains("'SystemFileCenterQuery'"));
        assertTrue(sql.contains("'system:file-center:query',\n  3,"));
        assertTrue(sql.contains("page_access.`menu_id` = @file_center_menu_id"));
        assertTrue(sql.contains("existing.`menu_id` = @file_center_query_id"));
    }

    private static String readMigration() throws IOException {
        ClassPathResource resource = new ClassPathResource(MIGRATION);
        try (var inputStream = resource.getInputStream()) {
            return new String(inputStream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
