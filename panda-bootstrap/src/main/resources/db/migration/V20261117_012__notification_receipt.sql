-- 必读回执：read_required=2 的公告需要用户显式确认，回执时间单独落库，便于统计「应回执 / 已回执」
ALTER TABLE `system_user_notification`
  ADD COLUMN `receipt_time` datetime DEFAULT NULL COMMENT '回执确认时间；null=未回执' AFTER `read_time`;
