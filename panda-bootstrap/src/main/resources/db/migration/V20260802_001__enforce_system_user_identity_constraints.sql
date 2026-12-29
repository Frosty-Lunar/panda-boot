-- Empty optional identities must be NULL so MySQL unique indexes permit multiple users without a phone or email.
UPDATE `system_users`
SET `mobile` = NULLIF(TRIM(`mobile`), '')
WHERE `mobile` IS NOT NULL;

UPDATE `system_users`
SET `email` = NULLIF(TRIM(`email`), '')
WHERE `email` IS NOT NULL;

ALTER TABLE `system_users`
  MODIFY COLUMN `mobile` varchar(11) NULL DEFAULT NULL COMMENT '手机号码',
  MODIFY COLUMN `email` varchar(50) NULL DEFAULT NULL COMMENT '用户邮箱',
  ADD UNIQUE KEY `uk_system_users_username` (`username`),
  ADD UNIQUE KEY `uk_system_users_mobile` (`mobile`),
  ADD UNIQUE KEY `uk_system_users_email` (`email`);
