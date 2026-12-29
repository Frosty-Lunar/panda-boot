package com.panda.mapper;

import com.mybatisflex.core.mybatis.FlexConfiguration;
import com.mybatisflex.spring.FlexSqlSessionFactoryBean;
import com.panda.system.domain.entity.SystemUserNotification;
import com.panda.system.infrastructure.persistence.mapper.dashboard.DashboardAnalyticsMapper;
import com.panda.system.infrastructure.persistence.mapper.SystemNotificationTargetMapper;
import com.panda.system.infrastructure.persistence.mapper.SystemUserNotificationMapper;
import com.panda.log.store.mysql.MysqlLogAnalyticsMapper;
import org.apache.ibatis.mapping.SqlCommandType;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import com.alibaba.druid.pool.DruidDataSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MapperXmlContractTest {

    @ParameterizedTest(name = "{0}")
    @MethodSource("statements")
    void mapperRegistrationLoadsPackagedXmlAndBindsEveryParameter(StatementCase testCase) throws Exception {
        // Register the interface exactly as MapperScan does, without a global XML resource scan or database.
        var factoryBean = new FlexSqlSessionFactoryBean();
        var dataSource = new DruidDataSource();
        dataSource.setUrl("jdbc:mysql://127.0.0.1:3306/mapper_test");
        factoryBean.setDataSource(dataSource);
        var configuration = new FlexConfiguration();
        factoryBean.setConfiguration(configuration);
        factoryBean.getObject();
        configuration.addMapper(testCase.mapper());
        String statementId = testCase.mapper().getName() + "." + testCase.method();
        assertTrue(configuration.hasStatement(statementId), statementId);
        var statement = configuration.getMappedStatement(statementId);
        assertTrue(statement.getResource().endsWith(".xml"), statement.getResource());
        assertEquals(testCase.command(), statement.getSqlCommandType());

        var boundSql = statement.getBoundSql(testCase.parameters());
        assertEquals(testCase.parameterCount(), boundSql.getParameterMappings().size());
        assertEquals(testCase.parameterCount(), boundSql.getSql().chars().filter(c -> c == '?').count());
        var parameters = configuration.newMetaObject(testCase.parameters());
        for (var mapping : boundSql.getParameterMappings()) {
            String property = mapping.getProperty();
            Object value = boundSql.hasAdditionalParameter(property)
                    ? boundSql.getAdditionalParameter(property) : parameters.getValue(property);
            assertNotNull(value, statementId + ": " + property);
        }
        String sql = boundSql.getSql().replaceAll("\\s+", " ").trim();
        assertTrue(sql.contains(testCase.requiredSql()), sql);
    }

    static Stream<StatementCase> statements() {
        LocalDateTime start = LocalDateTime.of(2026, 11, 13, 0, 0);
        Map<String, Object> times = Map.of("todayStart", start, "tomorrowStart", start.plusDays(1));
        var state = new SystemUserNotification();
        state.setId(11L);
        state.setNotificationId(13L);
        state.setUserId(7L);
        state.setReadTime(start);
        state.setReceiptTime(start);
        state.setRemovedTime(start);
        Map<String, Object> states = Map.of("states", List.of(state, state));
        return Stream.of(
                new StatementCase(MysqlLogAnalyticsMapper.class, "overview", times, SqlCommandType.SELECT, 4,
                        "AS loginToday"),
                new StatementCase(DashboardAnalyticsMapper.class, "selectOverviewStats",
                        Map.of("todayStart", start, "tomorrowStart", start.plusDays(1),
                                "publishedStatus", 1),
                        SqlCommandType.SELECT, 6, "AS announcementToday"),
                new StatementCase(SystemNotificationTargetMapper.class, "deleteByTargetTypeAndTargetIds",
                        Map.of("targetType", "user", "targetIds", List.of(7L, 9L)), SqlCommandType.DELETE, 3,
                        "WHERE n.target_type = ? AND nt.target_id IN"),
                new StatementCase(SystemUserNotificationMapper.class, "upsertReadStates", states, SqlCommandType.INSERT, 8,
                        "ON DUPLICATE KEY UPDATE read_time = COALESCE(read_time, VALUES(read_time))"),
                new StatementCase(SystemUserNotificationMapper.class, "upsertReceiptStates", states, SqlCommandType.INSERT, 10,
                        "ON DUPLICATE KEY UPDATE read_time = COALESCE(read_time, VALUES(read_time)), receipt_time = COALESCE(receipt_time, VALUES(receipt_time))"),
                new StatementCase(SystemUserNotificationMapper.class, "upsertRemovedStates", states, SqlCommandType.INSERT, 8,
                        "ON DUPLICATE KEY UPDATE removed_time = COALESCE(removed_time, VALUES(removed_time))"));
    }

    record StatementCase(Class<?> mapper, String method, Object parameters, SqlCommandType command,
                         int parameterCount, String requiredSql) {
        @Override
        public String toString() {
            return mapper.getSimpleName() + "." + method;
        }
    }
}
