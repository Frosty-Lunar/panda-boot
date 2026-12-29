package com.panda.api.log;

import java.util.List;

/** Callers must enforce access to the business record before requesting its history. */
public interface LogHistoryApi {
    List<AuditLogRecord> dataChanges(String table, String rowId, int limit);
}
