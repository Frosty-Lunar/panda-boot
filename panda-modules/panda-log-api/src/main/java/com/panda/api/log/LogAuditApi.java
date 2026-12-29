package com.panda.api.log;

import java.util.Map;

/** Business audit entry points. Operation records are emitted only after a successful commit. */
public interface LogAuditApi {
    void operation(String businessType, String businessId, String action, Map<String, ?> detail);

    /** Must run inside the business transaction; a storage failure rolls that transaction back. */
    void dataChanged(String table, String rowId, String action, Map<String, ?> before, Map<String, ?> after);
}
