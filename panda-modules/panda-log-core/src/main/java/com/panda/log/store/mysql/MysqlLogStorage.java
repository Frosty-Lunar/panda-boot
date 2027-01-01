package com.panda.log.store.mysql;

import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryColumn;
import com.mybatisflex.core.query.QueryWrapper;
import com.panda.api.log.*;
import com.panda.framework.query.AdvancedQueryBuilder.FieldSpec;
import com.panda.framework.query.AdvancedQueryBuilder.FieldType;
import com.panda.framework.query.AdvancedQueryBuilder;
import com.panda.log.api.AuditLogPage;
import com.panda.log.api.AuditLogQuery;
import com.panda.log.application.port.ApiLogRepository;
import com.panda.log.application.port.AuditLogReader;
import com.panda.log.application.port.LoginLogRepository;
import com.panda.log.application.port.LoginSessionLogRepository;
import com.panda.log.store.mysql.audit.MysqlAuditLogStore;
import com.panda.log.store.mysql.dataobject.SystemApiLogDO;
import com.panda.log.store.mysql.dataobject.SystemLoginLogDO;
import com.panda.log.store.mysql.mapper.SystemApiLogMapper;
import com.panda.log.store.mysql.mapper.SystemLoginLogMapper;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import static com.panda.log.store.mysql.dataobject.table.SystemApiLogDOTableDef.SYSTEM_API_LOG_DO;
import static com.panda.log.store.mysql.dataobject.table.SystemLoginLogDOTableDef.SYSTEM_LOGIN_LOG_DO;
import static com.mybatisflex.core.query.QueryMethods.*;

/** The sole storage implementation. No HTTP, dictionary, session or system-service dependency. */
@RequiredArgsConstructor
public class MysqlLogStorage implements LogAnalyticsApi, ApiLogRepository, AuditLogReader, LoginLogRepository,
        LoginSessionLogRepository {
    private static final int MAX_EXPORT_ROWS = 10_000;

    /** 接口日志允许高级查询的字段白名单 */
    private static final Map<String, FieldSpec> API_LOG_ADVANCED_FIELDS = Map.of(
            "username", new FieldSpec(SYSTEM_API_LOG_DO.USERNAME, FieldType.TEXT),
            "apiName", new FieldSpec(SYSTEM_API_LOG_DO.API_NAME, FieldType.TEXT),
            "requestMethod", new FieldSpec(SYSTEM_API_LOG_DO.REQUEST_METHOD, FieldType.TEXT),
            "requestUrl", new FieldSpec(SYSTEM_API_LOG_DO.REQUEST_URL, FieldType.TEXT),
            "clientIp", new FieldSpec(SYSTEM_API_LOG_DO.CLIENT_IP, FieldType.TEXT),
            "success", new FieldSpec(SYSTEM_API_LOG_DO.SUCCESS, FieldType.NUMBER),
            "duration", new FieldSpec(SYSTEM_API_LOG_DO.DURATION, FieldType.NUMBER),
            "responseStatus", new FieldSpec(SYSTEM_API_LOG_DO.RESPONSE_STATUS, FieldType.NUMBER),
            "startTime", new FieldSpec(SYSTEM_API_LOG_DO.START_TIME, FieldType.DATETIME)
    );

    /** 登录日志允许高级查询的字段白名单 */
    private static final Map<String, FieldSpec> LOGIN_LOG_ADVANCED_FIELDS = Map.of(
            "username", new FieldSpec(SYSTEM_LOGIN_LOG_DO.USERNAME, FieldType.TEXT),
            "realName", new FieldSpec(SYSTEM_LOGIN_LOG_DO.REAL_NAME, FieldType.TEXT),
            "loginIp", new FieldSpec(SYSTEM_LOGIN_LOG_DO.LOGIN_IP, FieldType.TEXT),
            "browser", new FieldSpec(SYSTEM_LOGIN_LOG_DO.BROWSER, FieldType.TEXT),
            "os", new FieldSpec(SYSTEM_LOGIN_LOG_DO.OS, FieldType.TEXT),
            "loginStatus", new FieldSpec(SYSTEM_LOGIN_LOG_DO.LOGIN_STATUS, FieldType.NUMBER),
            "loginType", new FieldSpec(SYSTEM_LOGIN_LOG_DO.LOGIN_TYPE, FieldType.NUMBER),
            "loginTime", new FieldSpec(SYSTEM_LOGIN_LOG_DO.LOGIN_TIME, FieldType.DATETIME)
    );
    private final SystemApiLogMapper apiMapper;
    private final SystemLoginLogMapper loginMapper;
    private final MysqlLogAnalyticsMapper analyticsMapper;
    private final MysqlAuditLogStore auditStore;

    @Override
    @Transactional(propagation = Propagation.REQUIRED, rollbackFor = Exception.class)
    public void writeAll(List<LogEvent> events) {
        for (LogEvent event : List.copyOf(events)) {
            int inserted = switch (Objects.requireNonNull(event)) {
                case ApiLogEvent api -> apiMapper.insertSelective(LogSnapshotMapping.entity(api));
                case LoginLogEvent login -> loginMapper.insertSelective(LogSnapshotMapping.entity(login));
                case AuditLogEvent audit -> {
                    auditStore.save(audit);
                    yield 1;
                }
            };
            if (inserted != 1) {
                throw new IllegalStateException("Log snapshot was not inserted");
            }
        }
    }

    @Override
    public AuditLogPage findAuditLogs(AuditLogQuery query) { return auditStore.findAuditLogs(query); }

    @Override
    public Optional<AuditLogRecord> findAuditLog(long id) { return auditStore.findAuditLog(id); }

    @Override
    public LogPage<ApiLogEvent> findApiLogs(ApiLogQuery query) {
        QueryWrapper wrapper = apiQuery(query).select(
                SYSTEM_API_LOG_DO.ID, SYSTEM_API_LOG_DO.CREATE_TIME,
                SYSTEM_API_LOG_DO.TRACE_ID, SYSTEM_API_LOG_DO.USER_ID, SYSTEM_API_LOG_DO.USERNAME,
                SYSTEM_API_LOG_DO.REAL_NAME, SYSTEM_API_LOG_DO.API_NAME, SYSTEM_API_LOG_DO.API_DESCRIPTION,
                SYSTEM_API_LOG_DO.REQUEST_METHOD, SYSTEM_API_LOG_DO.REQUEST_URL,
                SYSTEM_API_LOG_DO.CLIENT_IP, SYSTEM_API_LOG_DO.BROWSER, SYSTEM_API_LOG_DO.OS,
                SYSTEM_API_LOG_DO.START_TIME, SYSTEM_API_LOG_DO.END_TIME, SYSTEM_API_LOG_DO.DURATION,
                SYSTEM_API_LOG_DO.SUCCESS, SYSTEM_API_LOG_DO.ERROR_MESSAGE, SYSTEM_API_LOG_DO.RESPONSE_STATUS);
        Page<SystemApiLogDO> page = apiMapper.paginate(new Page<>(query.pageNo(), query.pageSize()), wrapper);
        return new LogPage<>(page.getRecords().stream().map(LogSnapshotMapping::snapshot).toList(), page.getTotalRow());
    }

    @Override
    public Optional<ApiLogEvent> findApiLog(long id) {
        return Optional.ofNullable(apiMapper.selectOneById(id)).map(LogSnapshotMapping::snapshot);
    }

    @Override
    public List<ApiLogEvent> exportApiLogs(ApiLogQuery query, int limit) {
        return apiMapper.selectListByQuery(apiQuery(query).limit(exportLimit(limit))).stream()
                .map(LogSnapshotMapping::snapshot).toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteApiLogs(List<Long> ids) {
        return !ids.isEmpty() && apiMapper.deleteBatchByIds(ids) > 0;
    }

    @Override
    public boolean clearApiLogs() { return apiMapper.truncateAll() >= 0; }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int cleanApiLogs(LocalDateTime cutoff) { return apiMapper.deleteExpiredBefore(cutoff); }

    @Override
    public ApiLogStats apiStats(LocalDateTime todayStart, LocalDateTime tomorrowStart) {
        ApiLogStatsRow row = apiMapper.selectStats(todayStart, tomorrowStart);
        return row == null ? new ApiLogStats(0, 0, 0, 0, 0, 0.0) : row.snapshot();
    }

    private QueryWrapper apiQuery(ApiLogQuery q) {
        QueryWrapper query = QueryWrapper.create().from(SYSTEM_API_LOG_DO)
                .where(SYSTEM_API_LOG_DO.TRACE_ID.eq(q.traceId()).when(notBlank(q.traceId())))
                .and(SYSTEM_API_LOG_DO.USERNAME.like(q.username()).when(notBlank(q.username())))
                .and(SYSTEM_API_LOG_DO.API_NAME.like(q.apiName()).when(notBlank(q.apiName())))
                .and(SYSTEM_API_LOG_DO.REQUEST_METHOD.eq(q.requestMethod()).when(notBlank(q.requestMethod())))
                .and(SYSTEM_API_LOG_DO.REQUEST_URL.like(q.requestUrl()).when(notBlank(q.requestUrl())))
                .and(SYSTEM_API_LOG_DO.CLIENT_IP.eq(q.clientIp()).when(notBlank(q.clientIp())))
                .and(SYSTEM_API_LOG_DO.SUCCESS.eq(q.success()).when(q.success() != null))
                .and(SYSTEM_API_LOG_DO.START_TIME.ge(q.startTimeBegin()).when(q.startTimeBegin() != null))
                .and(SYSTEM_API_LOG_DO.START_TIME.le(q.startTimeEnd()).when(q.startTimeEnd() != null))
                .and(SYSTEM_API_LOG_DO.DURATION.ge(q.durationMin()).when(q.durationMin() != null))
                .and(SYSTEM_API_LOG_DO.DURATION.le(q.durationMax()).when(q.durationMax() != null))
                .orderBy(SYSTEM_API_LOG_DO.CREATE_TIME.desc());
        return AdvancedQueryBuilder.apply(query, q.advancedQuery(), API_LOG_ADVANCED_FIELDS);
    }

    @Override
    public LogPage<LoginLogEvent> findLoginLogs(LoginLogQuery query) {
        Page<SystemLoginLogDO> page = loginMapper.paginate(new Page<>(query.pageNo(), query.pageSize()), loginQuery(query));
        return new LogPage<>(page.getRecords().stream().map(LogSnapshotMapping::snapshot).toList(), page.getTotalRow());
    }

    @Override
    public Optional<LoginLogEvent> findLoginLog(long id) {
        return Optional.ofNullable(loginMapper.selectOneById(id)).map(LogSnapshotMapping::snapshot);
    }

    @Override
    public List<LoginLogEvent> findLoginLogsByIds(List<Long> ids) {
        if (ids.isEmpty()) { return List.of(); }
        return loginMapper.selectListByIds(ids).stream().map(LogSnapshotMapping::snapshot).toList();
    }

    @Override
    public List<LoginLogEvent> exportLoginLogs(LoginLogQuery query, int limit) {
        return loginMapper.selectListByQuery(loginQuery(query).limit(exportLimit(limit))).stream()
                .map(LogSnapshotMapping::snapshot).toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteLoginLogs(List<Long> ids) {
        return !ids.isEmpty() && loginMapper.deleteBatchByIds(ids) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int cleanLoginLogs(LocalDateTime cutoff) { return loginMapper.deleteExpiredBefore(cutoff, 1); }

    private QueryWrapper loginQuery(LoginLogQuery q) {
        QueryWrapper query = QueryWrapper.create().from(SYSTEM_LOGIN_LOG_DO)
                .where(SYSTEM_LOGIN_LOG_DO.USERNAME.like(q.username()).when(notBlank(q.username())))
                .and(SYSTEM_LOGIN_LOG_DO.REAL_NAME.like(q.realName()).when(notBlank(q.realName())))
                .and(SYSTEM_LOGIN_LOG_DO.LOGIN_IP.like(q.loginIp()).when(notBlank(q.loginIp())))
                .and(SYSTEM_LOGIN_LOG_DO.USER_ID.eq(q.userId()).when(q.userId() != null))
                .and(SYSTEM_LOGIN_LOG_DO.LOGIN_STATUS.eq(q.loginStatus()).when(q.loginStatus() != null))
                .and(SYSTEM_LOGIN_LOG_DO.LOGIN_TYPE.eq(q.loginType()).when(q.loginType() != null))
                .and(SYSTEM_LOGIN_LOG_DO.LOGIN_TIME.ge(q.loginStartTime()).when(q.loginStartTime() != null))
                .and(SYSTEM_LOGIN_LOG_DO.LOGIN_TIME.le(q.loginEndTime()).when(q.loginEndTime() != null))
                .orderBy(SYSTEM_LOGIN_LOG_DO.LOGIN_TIME.desc());
        return AdvancedQueryBuilder.apply(query, q.advancedQuery(), LOGIN_LOG_ADVANCED_FIELDS);
    }

    public List<LoginLogEvent> findOpenLoginLogs(List<Long> userIds, List<String> fingerprints) {
        if (userIds.isEmpty() || fingerprints.isEmpty()) { return List.of(); }
        return loginMapper.selectListByQuery(QueryWrapper.create()
                .where(SYSTEM_LOGIN_LOG_DO.USER_ID.in(userIds))
                .and(SYSTEM_LOGIN_LOG_DO.TOKEN_FINGERPRINT.in(fingerprints))
                .and(SYSTEM_LOGIN_LOG_DO.LOGOUT_TIME.isNull()).and(SYSTEM_LOGIN_LOG_DO.LOGIN_STATUS.eq(1))
                .orderBy(SYSTEM_LOGIN_LOG_DO.LOGIN_TIME.desc())).stream().map(LogSnapshotMapping::snapshot).toList();
    }

    @Override
    public Optional<LoginLogEvent> findLatestOpenLoginLog(String fingerprint) {
        return Optional.ofNullable(loginMapper.selectOneByQuery(openQuery(fingerprint)
                .orderBy(SYSTEM_LOGIN_LOG_DO.LOGIN_TIME.desc()).limit(1))).map(LogSnapshotMapping::snapshot);
    }

    @Override
    public boolean hasOpenLoginLog(Long userId, String fingerprint) {
        return loginMapper.selectOneByQuery(openQuery(fingerprint)
                .and(SYSTEM_LOGIN_LOG_DO.USER_ID.eq(userId)).limit(1)) != null;
    }

    private QueryWrapper openQuery(String fingerprint) {
        Objects.requireNonNull(fingerprint, "tokenFingerprint");
        return QueryWrapper.create().where(SYSTEM_LOGIN_LOG_DO.TOKEN_FINGERPRINT.eq(fingerprint))
                .and(SYSTEM_LOGIN_LOG_DO.LOGOUT_TIME.isNull()).and(SYSTEM_LOGIN_LOG_DO.LOGIN_STATUS.eq(1));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int reconcileOpenLoginLogs(Long userId, List<String> activeFingerprints,
                                      LocalDateTime logoutTime, String message) {
        Objects.requireNonNull(userId, "userId");
        QueryWrapper query = QueryWrapper.create().where(SYSTEM_LOGIN_LOG_DO.USER_ID.eq(userId))
                .and(SYSTEM_LOGIN_LOG_DO.LOGOUT_TIME.isNull()).and(SYSTEM_LOGIN_LOG_DO.LOGIN_STATUS.eq(1));
        if (!activeFingerprints.isEmpty()) {
            query.and(SYSTEM_LOGIN_LOG_DO.TOKEN_FINGERPRINT.isNull()
                    .or(SYSTEM_LOGIN_LOG_DO.TOKEN_FINGERPRINT.notIn(activeFingerprints)));
        }
        return loginMapper.updateByQuery(SystemLoginLogDO.builder().logoutTime(logoutTime).logoutMessage(message).build(), query);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int closeLoginLog(long id, LocalDateTime logoutTime, Long duration, String message, Long updater) {
        // An already closed session must not be reopened or have its historical duration overwritten.
        // 审计字段 update_time/updater 由 UpdateListener 统一维护；这里显式 updater 会被监听器覆盖，
        // 不再手写，参数保留仅作接口契约与调用方语义。
        return loginMapper.updateByQuery(SystemLoginLogDO.builder().logoutTime(logoutTime).duration(duration)
                        .logoutMessage(message).build(),
                QueryWrapper.create().where(SYSTEM_LOGIN_LOG_DO.ID.eq(id)).and(SYSTEM_LOGIN_LOG_DO.LOGOUT_TIME.isNull()));
    }

    @Transactional(rollbackFor = Exception.class)
    public int closeOpenLoginLogs(String fingerprint, LocalDateTime logoutTime, String message) {
        return loginMapper.updateByQuery(SystemLoginLogDO.builder().logoutTime(logoutTime).logoutMessage(message).build(),
                openQuery(fingerprint));
    }

    @Override
    public LogAnalytics analytics(LocalDateTime todayStart, LocalDateTime tomorrowStart, LocalDateTime windowStart) {
        var totals = analyticsMapper.overview(todayStart, tomorrowStart);
        QueryColumn hourColumn = hour(SYSTEM_API_LOG_DO.CREATE_TIME);
        List<LogAnalytics.HourlyCount> hourly = apiMapper.selectListByQueryAs(QueryWrapper.create()
                .select(hourColumn.as("h"), SYSTEM_API_LOG_DO.SUCCESS, count().as("cnt")).from(SYSTEM_API_LOG_DO)
                .where(SYSTEM_API_LOG_DO.CREATE_TIME.ge(todayStart)).and(SYSTEM_API_LOG_DO.CREATE_TIME.lt(tomorrowStart))
                .groupBy(hourColumn, SYSTEM_API_LOG_DO.SUCCESS), AggregateRow.class).stream()
                .map(row -> new LogAnalytics.HourlyCount(row.getH(), row.getSuccess(), row.getCnt())).toList();
        QueryColumn period = column("DATE_FORMAT(create_time, '%Y-%m')");
        List<LogAnalytics.Count> monthly = apiCounts(period, windowStart, tomorrowStart);
        List<LogAnalytics.Count> browsers = apiCounts(SYSTEM_API_LOG_DO.BROWSER, windowStart, tomorrowStart);
        List<LogAnalytics.Count> methods = apiCounts(SYSTEM_API_LOG_DO.REQUEST_METHOD, windowStart, tomorrowStart);
        List<LogAnalytics.Count> systems = loginMapper.selectListByQueryAs(QueryWrapper.create()
                .select(SYSTEM_LOGIN_LOG_DO.OS.as("label"), count().as("cnt")).from(SYSTEM_LOGIN_LOG_DO)
                .where(SYSTEM_LOGIN_LOG_DO.LOGIN_STATUS.eq(1)).and(SYSTEM_LOGIN_LOG_DO.LOGIN_TIME.ge(windowStart))
                .and(SYSTEM_LOGIN_LOG_DO.LOGIN_TIME.lt(tomorrowStart)).groupBy(SYSTEM_LOGIN_LOG_DO.OS), AggregateRow.class)
                .stream().map(row -> new LogAnalytics.Count(row.getLabel(), row.getCnt())).toList();
        return new LogAnalytics(totals == null ? 0 : totals.getVisitTotal(), totals == null ? 0 : totals.getVisitToday(),
                totals == null ? 0 : totals.getLoginTotal(), totals == null ? 0 : totals.getLoginToday(),
                hourly, monthly, browsers, methods, systems);
    }

    private List<LogAnalytics.Count> apiCounts(QueryColumn category, LocalDateTime start, LocalDateTime end) {
        return apiMapper.selectListByQueryAs(QueryWrapper.create()
                .select(category.as("label"), count().as("cnt")).from(SYSTEM_API_LOG_DO)
                .where(SYSTEM_API_LOG_DO.CREATE_TIME.ge(start)).and(SYSTEM_API_LOG_DO.CREATE_TIME.lt(end))
                .groupBy(category), AggregateRow.class).stream()
                .map(row -> new LogAnalytics.Count(row.getLabel(), row.getCnt())).toList();
    }

    private static int exportLimit(int limit) {
        if (limit < 1) { throw new IllegalArgumentException("Export limit must be positive"); }
        return Math.min(limit, MAX_EXPORT_ROWS);
    }

    private static boolean notBlank(String value) { return value != null && !value.isBlank(); }

    @Data
    public static class AggregateRow {
        private String label;
        private Integer h;
        private Integer success;
        private Long cnt;
    }
}
