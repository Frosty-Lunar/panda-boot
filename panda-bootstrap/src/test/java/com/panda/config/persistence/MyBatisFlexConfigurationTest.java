package com.panda.config.persistence;

import com.panda.config.persistence.MyBatisFlexConfiguration;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.mybatisflex.core.audit.AuditManager;
import org.junit.jupiter.api.Test;

class MyBatisFlexConfigurationTest {

    @Test
    void globalSqlAuditIsDisabledToAvoidLoggingBoundParameters() {
        new MyBatisFlexConfiguration();

        assertFalse(AuditManager.isAuditEnable());
    }
}
