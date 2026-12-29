-- Append-only operation, exception and explicitly recorded data-change audits.
-- Existing API/login tables and their data are intentionally unchanged. No tenant columns or triggers.
CREATE TABLE system_audit_log (
    id BIGINT NOT NULL,
    log_type VARCHAR(20) NOT NULL,
    recorded_at DATETIME(6) NOT NULL,
    user_id BIGINT NULL,
    username VARCHAR(100) NULL,
    login_domain VARCHAR(20) NULL,
    trace_id VARCHAR(64) NULL,
    business_type VARCHAR(128) NULL,
    business_id VARCHAR(128) NULL,
    action VARCHAR(256) NULL,
    detail TEXT NULL,
    PRIMARY KEY (id),
    KEY idx_audit_recorded_at (recorded_at, id),
    KEY idx_audit_type_time (log_type, recorded_at),
    KEY idx_audit_business_time (business_type, business_id, recorded_at),
    KEY idx_audit_trace_id (trace_id),
    CONSTRAINT chk_audit_log_type CHECK (log_type IN ('OPERATION', 'EXCEPTION', 'DATA_CHANGE')),
    CONSTRAINT chk_audit_login_domain CHECK (login_domain IS NULL OR login_domain IN ('admin', 'user'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
