-- =============================================================================
-- 通知公告：阅读与发布设置字段扩展（对齐 Panis 参考设计）
--
-- 1. deliver_popup 语义扩展为「展示方式」枚举：0=公告栏（默认），1=登录弹窗，2=顶部横幅，3=置顶
--    存量 0/1 天然兼容（1 仍为登录弹窗提醒）。
-- 2. read_required 语义扩展为「阅读要求」三档：0=无要求，1=必读，2=必读并回执
--    存量 1（需要确认已读）迁移为 2（必读并回执），保持既有行为不变。
-- 3. 新增 remind_channels：发布提醒渠道（INAPP=站内信，EMAIL=邮件，SMS=短信；逗号分隔）。
-- 4. publish_time / publish_end_time 注释更新：开始为空=立即发布，结束为空=长期有效。
-- =============================================================================

ALTER TABLE `system_notification`
    MODIFY COLUMN `deliver_popup` int NOT NULL DEFAULT 0 COMMENT '展示方式：0=公告栏（默认），1=登录弹窗，2=顶部横幅，3=置顶',
    MODIFY COLUMN `read_required` int NOT NULL DEFAULT 0 COMMENT '阅读要求：0=无要求，1=必读，2=必读并回执';

UPDATE `system_notification` SET `read_required` = 2 WHERE `read_required` = 1;

ALTER TABLE `system_notification`
    ADD COLUMN `remind_channels` varchar(64) NOT NULL DEFAULT 'INAPP' COMMENT '发布提醒渠道：INAPP=站内信，EMAIL=邮件，SMS=短信；逗号分隔' AFTER `read_required`;

ALTER TABLE `system_notification`
    MODIFY COLUMN `publish_time` datetime DEFAULT NULL COMMENT '定时发布开始时间；为空表示立即发布',
    MODIFY COLUMN `publish_end_time` datetime DEFAULT NULL COMMENT '过期时间；为空表示长期有效';
