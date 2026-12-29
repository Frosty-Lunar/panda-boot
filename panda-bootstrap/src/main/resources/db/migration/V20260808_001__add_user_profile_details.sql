-- Keep user-maintained profile content separate from the administrator-owned remark field.
ALTER TABLE `system_users`
  ADD COLUMN `contact_address` VARCHAR(255) NULL COMMENT '用户联系地址' AFTER `avatar`,
  ADD COLUMN `introduction` VARCHAR(500) NULL COMMENT '用户个人介绍' AFTER `contact_address`;
