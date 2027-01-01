package com.panda.log.store.mysql.audit;

import com.panda.api.log.AuditLogEvent;
import com.panda.api.log.AuditLogRecord;
import com.panda.api.log.LogActor;
import com.panda.api.log.LogType;
import com.panda.log.api.AuditLogPage;
import com.panda.log.api.AuditLogQuery;
import com.panda.log.store.mysql.dataobject.AuditLogDO;
import com.panda.log.store.mysql.mapper.AuditLogMapper;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;

import java.util.Optional;

import static com.panda.log.store.mysql.dataobject.table.AuditLogDOTableDef.AUDIT_LOG_DO;

/** Internal store; the enclosing storage owns write transactions. */
public class MysqlAuditLogStore {
    private final AuditLogMapper mapper;

    public MysqlAuditLogStore(AuditLogMapper mapper) {
        this.mapper = mapper;
    }

    public void save(AuditLogEvent event) {
        var row = new AuditLogDO();
        row.setLogType(event.type().name());
        row.setRecordedAt(event.recordedAt());
        row.setUserId(event.actor().userId());
        row.setUsername(event.actor().username());
        row.setTraceId(event.actor().traceId());
        row.setBusinessType(event.businessType());
        row.setBusinessId(event.businessId());
        row.setAction(event.action());
        row.setDetail(event.detail());
        if (mapper.insert(row) != 1) {
            throw new IllegalStateException("Audit log insert did not affect one row");
        }
    }

    public AuditLogPage findAuditLogs(AuditLogQuery query) {
        var table = AUDIT_LOG_DO;
        QueryWrapper wrapper = QueryWrapper.create().select(table.ALL_COLUMNS).from(table)
                .where(table.LOG_TYPE.eq(query.type() == null ? null : query.type().name()).when(query.type() != null))
                .and(table.BUSINESS_TYPE.eq(query.businessType()).when(hasText(query.businessType())))
                .and(table.BUSINESS_ID.eq(query.businessId()).when(hasText(query.businessId())))
                .and(table.TRACE_ID.eq(query.traceId()).when(hasText(query.traceId())))
                .and(table.RECORDED_AT.ge(query.startTime()).when(query.startTime() != null))
                .and(table.RECORDED_AT.le(query.endTime()).when(query.endTime() != null))
                .orderBy(table.RECORDED_AT, false).orderBy(table.ID, false);
        Page<AuditLogDO> page = mapper.paginate(new Page<>(query.pageNo(), query.pageSize()), wrapper);
        return new AuditLogPage(page.getRecords().stream().map(MysqlAuditLogStore::record).toList(), page.getTotalRow());
    }

    public Optional<AuditLogRecord> findAuditLog(long id) {
        return Optional.ofNullable(mapper.selectOneById(id)).map(MysqlAuditLogStore::record);
    }

    private static AuditLogRecord record(AuditLogDO row) {
        return new AuditLogRecord(row.getId(), new AuditLogEvent(LogType.valueOf(row.getLogType()),
                row.getRecordedAt(), new LogActor(row.getUserId(), row.getUsername(), null, row.getTraceId()),
                row.getBusinessType(), row.getBusinessId(), row.getAction(), row.getDetail()));
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
