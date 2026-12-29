-- Clean invalid relation rows before adding constraints.
DELETE rm
FROM `system_role_menu` rm
LEFT JOIN `system_role` r ON r.`id` = rm.`role_id`
WHERE r.`id` IS NULL;

DELETE rm
FROM `system_role_menu` rm
LEFT JOIN `system_menu` m ON m.`id` = rm.`menu_id`
WHERE m.`id` IS NULL;

DELETE ur
FROM `system_user_role` ur
LEFT JOIN `system_users` u ON u.`id` = ur.`user_id`
WHERE u.`id` IS NULL;

DELETE ur
FROM `system_user_role` ur
LEFT JOIN `system_role` r ON r.`id` = ur.`role_id`
WHERE r.`id` IS NULL;

-- Keep the earliest relation row when historical duplicates exist.
DELETE rm1
FROM `system_role_menu` rm1
JOIN `system_role_menu` rm2
  ON rm1.`role_id` = rm2.`role_id`
 AND rm1.`menu_id` = rm2.`menu_id`
 AND rm1.`id` > rm2.`id`;

DELETE ur1
FROM `system_user_role` ur1
JOIN `system_user_role` ur2
  ON ur1.`user_id` = ur2.`user_id`
 AND ur1.`role_id` = ur2.`role_id`
 AND ur1.`id` > ur2.`id`;

ALTER TABLE `system_role_menu`
  ADD UNIQUE KEY `uk_system_role_menu_role_menu` (`role_id`, `menu_id`),
  ADD KEY `idx_system_role_menu_menu_id` (`menu_id`);

ALTER TABLE `system_user_role`
  ADD UNIQUE KEY `uk_system_user_role_user_role` (`user_id`, `role_id`),
  ADD KEY `idx_system_user_role_role_id` (`role_id`);

ALTER TABLE `system_role`
  ADD UNIQUE KEY `uk_system_role_name` (`name`),
  ADD UNIQUE KEY `uk_system_role_code` (`code`),
  ADD KEY `idx_system_role_status_scope_sort` (`status`, `platform_scope`, `sort`);
