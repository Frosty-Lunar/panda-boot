package com.panda.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.Properties;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.core.io.ClassPathResource;

class ActuatorManagementConfigTest {

    @Test
    void managementPortStaysIsolatedAndWebEndpointsAreDisabled() {
        YamlPropertiesFactoryBean yaml = new YamlPropertiesFactoryBean();
        yaml.setResources(new ClassPathResource("application.yaml"));
        Properties props = yaml.getObject();
        assertNotNull(props);

        assertEquals("8888", props.getProperty("server.port"));
        assertEquals(
                "127.0.0.1",
                props.getProperty("management.server.address"));
        assertEquals("8889", props.getProperty("management.server.port"));
        assertNotEquals(
                props.getProperty("server.port"),
                props.getProperty("management.server.port"));
        // 系统摘要由业务接口在服务端聚合 MeterRegistry 指标，Actuator Web 端点整体关闭
        assertEquals(
                "",
                props.getProperty("management.endpoints.web.exposure.include"));
        assertNull(props.getProperty("management.endpoints.web.cors.allowed-origins"));
        assertNull(props.getProperty("management.endpoints.web.cors.allowed-methods"));
        assertEquals(
                "${spring.application.name}",
                props.getProperty("management.metrics.tags.application"));
        assertEquals(
                "false",
                props.getProperty("springdoc.api-docs.enabled"));
        assertEquals(
                "false",
                props.getProperty("springdoc.swagger-ui.enabled"));
    }

    @Test
    void localConfigurationDoesNotExposeDruidMonitoringServletOrExecutableSqlLogs() {
        YamlPropertiesFactoryBean yaml = new YamlPropertiesFactoryBean();
        yaml.setResources(new ClassPathResource("application-local.yaml"));
        Properties props = yaml.getObject();
        assertNotNull(props);

        assertEquals(
                "false",
                props.getProperty("spring.datasource.druid.filter.slf4j.statement-executable-sql-log-enable"));
        assertNull(props.getProperty("spring.datasource.druid.web-stat-filter.enabled"));
        assertNull(props.getProperty("spring.datasource.druid.web-stat-filter.url-pattern"));
        assertNull(props.getProperty("spring.datasource.druid.stat-view-servlet.enabled"));
        assertNull(props.getProperty("spring.datasource.druid.stat-view-servlet.url-pattern"));
        assertEquals("false", props.getProperty("sa-token.is-log"));
        assertEquals("false", props.getProperty("sa-token.is-print"));
        assertEquals(
                "http://localhost:5999",
                props.getProperty("panda.cors.allowed-origins"));
    }
}
