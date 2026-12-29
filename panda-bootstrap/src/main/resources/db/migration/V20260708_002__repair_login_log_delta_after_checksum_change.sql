-- Apply login-log delta that must not be added to already-applied V20260708_001.

CREATE INDEX `idx_system_login_log_domain_token_status`
  ON `system_login_log` (`login_domain`, `token`, `login_status`, `logout_time`, `login_time`);

UPDATE `system_dict_item` di
JOIN `system_dict_type` dt ON dt.`id` = di.`dict_type_id`
SET di.`color_type` = CASE
  WHEN dt.`type_code` = 'login_type' AND di.`value` IN ('1', '2', '3') THEN '#1677ff'
  WHEN dt.`type_code` = 'login_type' AND di.`value` = '5' THEN '#ff4d4f'
  WHEN dt.`type_code` = 'login_status' AND di.`value` = '1' THEN '#52c41a'
  WHEN dt.`type_code` = 'login_status' AND di.`value` = '0' THEN '#ff4d4f'
  ELSE di.`color_type`
END
WHERE dt.`type_code` IN ('login_type', 'login_status');
