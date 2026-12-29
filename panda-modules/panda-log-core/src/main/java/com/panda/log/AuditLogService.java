package com.panda.log;

import com.panda.api.log.AuditLogRecord;
import com.panda.api.log.LogHistoryApi;
import com.panda.api.log.LogType;
import com.panda.common.exception.BusinessException;
import com.panda.log.api.AuditLogPage;
import com.panda.log.api.AuditLogQuery;
import com.panda.log.store.mysql.MysqlLogStorage;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class AuditLogService implements LogHistoryApi {
    private final MysqlLogStorage storage;

    public AuditLogService(MysqlLogStorage storage) {
        this.storage = storage;
    }

    public AuditLogPage page(AuditLogQuery query) {
        return storage.findAuditLogs(query);
    }

    public AuditLogRecord detail(long id) {
        return storage.findAuditLog(id).orElseThrow(() -> new BusinessException("审计日志不存在"));
    }

    @Override
    public List<AuditLogRecord> dataChanges(String table, String rowId, int limit) {
        if (table == null || table.isBlank() || rowId == null || rowId.isBlank()) {
            throw new BusinessException("数据变更历史必须指定业务表及记录标识");
        }
        return page(new AuditLogQuery(1, limit, LogType.DATA_CHANGE, table, rowId, null, null, null)).records();
    }

}
