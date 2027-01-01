package com.panda.log.store.mysql.dataobject;

import com.mybatisflex.annotation.Table;
import com.panda.framework.entity.BaseDO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.Accessors;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;

@EqualsAndHashCode(callSuper = true)
@Data
@Accessors(chain = true)
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@Table("system_audit_log")
public class AuditLogDO extends BaseDO {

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
