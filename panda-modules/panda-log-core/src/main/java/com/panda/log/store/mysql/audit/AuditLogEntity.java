package com.panda.log.store.mysql.audit;

import com.panda.framework.entity.BaseEntity;
import com.mybatisflex.annotation.Table;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Table("system_audit_log")
public class AuditLogEntity extends BaseEntity {
    private String logType;
    private LocalDateTime recordedAt;
    private Long userId;
    private String username;
    private String traceId;
    private String businessType;
    private String businessId;
    private String action;
    private String detail;
}
