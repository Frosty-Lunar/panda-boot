package com.panda.log.store.mysql;

import com.panda.log.mapper.monitor.SystemApiLogMapper;
import com.panda.log.mapper.monitor.SystemLoginLogMapper;
import com.panda.log.store.mysql.audit.AuditLogMapper;
import com.panda.log.store.mysql.audit.MysqlAuditLogStore;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

/** Registers MySQL log storage, audit helpers and their Mapper scanning boundary. */
@Configuration(proxyBeanMethods = false)
@Import(MysqlLogMapperConfiguration.class)
public class MysqlLogStorageConfiguration {

    @Bean
    MysqlAuditLogStore mysqlAuditLogStore(AuditLogMapper mapper) {
        return new MysqlAuditLogStore(mapper);
    }

    @Bean
    MysqlLogStorage mysqlLogStorage(SystemApiLogMapper apiMapper, SystemLoginLogMapper loginMapper,
                                    MysqlLogAnalyticsMapper analyticsMapper, MysqlAuditLogStore auditStore) {
        return new MysqlLogStorage(apiMapper, loginMapper, analyticsMapper, auditStore);
    }
}
