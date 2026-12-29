-- Login audit records must never retain replayable Sa-Token values. Preserve correlation for
-- existing records by fingerprinting before the raw column is removed.

ALTER TABLE `system_login_log`
  ADD COLUMN `token_fingerprint` CHAR(64) NULL AFTER `logout_message`;

UPDATE `system_login_log`
SET `token_fingerprint` = SHA2(`token`, 256)
WHERE `token` IS NOT NULL AND `token` <> '';

ALTER TABLE `system_login_log`
  DROP INDEX `idx_system_login_log_domain_token_status`,
  DROP COLUMN `session_id`,
  DROP COLUMN `token`,
  ADD INDEX `idx_system_login_log_domain_token_fingerprint_status`
    (`login_domain`, `token_fingerprint`, `login_status`, `logout_time`, `login_time`);
