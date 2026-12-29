package com.panda.config;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

class LogbackConfigurationTest {

    private String readResource(String path) throws IOException {
        ClassPathResource resource = new ClassPathResource(path);
        try (var inputStream = resource.getInputStream()) {
            return new String(inputStream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test
    void mapperSqlLogsAreIsolatedToSqlLogFileAndGatedByConfigurableLevel() throws IOException {
        String configuration = readResource("logback-spring.xml");

        // Mapper SQL（含绑定参数）只允许进入 sql.log：
        // 级别由 panda.log.sql-level 控制，且 additivity=false 阻止外溢到 app/sys 日志
        assertTrue(configuration.contains(
                "<logger name=\"com.panda.mapper\" level=\"${SQL_LEVEL}\" additivity=\"false\">"));
        assertFalse(configuration.contains(
                "<logger name=\"com.panda.mapper\" level=\"WARN\""));
    }

    @Test
    void sqlLogLevelDefaultsToInfoSoBoundParametersStayOffInProduction() throws IOException {
        String configuration = readResource("application.yaml");

        assertTrue(configuration.contains("sql-level: INFO"));
    }

    @Test
    void everyRollingPolicyCleansExpiredArchivesOnStartup() throws IOException {
        String configuration = readResource("logback-spring.xml");
        int policies = configuration.split("SizeAndTimeBasedRollingPolicy", -1).length - 1;
        int cleanups = configuration.split("cleanHistoryOnStart", -1).length - 1;

        assertTrue(policies > 0);
        assertTrue(cleanups >= policies);
    }
}
