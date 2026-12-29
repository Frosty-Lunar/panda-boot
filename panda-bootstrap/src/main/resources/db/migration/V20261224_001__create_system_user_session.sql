-- 权威会话状态落库：替换原先由 Redis Hash + 投影索引承载的在线会话。
--
-- 为什么不再需要投影索引与修复流程：
-- 原实现用 ZSET 手工维护 online / user:{id} / ip:{hash} 三份倒排结构，
-- 因为 Redis 不提供二级索引，索引与主数据必然可能分叉，于是又衍生出
-- 「脏账号队列 + 修复游标 + 有界修复」一整套补偿机制。本表用普通索引列
-- 直接表达同样的筛选能力，主数据与查询路径在同一个事务内写入，
-- 不存在需要修复的分叉。
--
-- 时间统一用 BIGINT 毫秒：
-- SessionRecord 的全部时间字段在 Java 侧都是 long，直接映射可避免时区转换；
-- 原 Lua 使用 Redis TIME 是为规避多实例时钟漂移，落库后由应用侧 Clock 统一。
CREATE TABLE IF NOT EXISTS `system_user_session` (
  `session_id` VARCHAR(52) NOT NULL COMMENT '会话标识：用户ID(最多19位)+点+32位十六进制',
  `user_id` BIGINT NOT NULL COMMENT '所有者账号 ID',
  `auth_version` BIGINT NOT NULL COMMENT '签发时的账号认证版本',
  `revision` BIGINT NOT NULL COMMENT '乐观锁版本，每次状态变更递增',
  `state` VARCHAR(16) NOT NULL COMMENT 'ACTIVE / REVOKED',
  `created_at` BIGINT NOT NULL COMMENT '创建时间（毫秒）',
  `expires_at` BIGINT NOT NULL COMMENT '绝对过期时间（毫秒），刷新不得越过',
  `refresh_expires_at` BIGINT NOT NULL COMMENT '当前 refresh 凭据过期时间（毫秒）',
  `last_seen_at` BIGINT NOT NULL COMMENT '最近刷新时间（毫秒）',
  `refresh_digest` VARCHAR(64) NOT NULL DEFAULT '' COMMENT '当前 refresh 凭据摘要，消费后置空',
  `access_fingerprint` VARCHAR(64) NOT NULL DEFAULT '' COMMENT '当前 access 凭据摘要',
  `access_expires_at` BIGINT NOT NULL DEFAULT 0 COMMENT '当前 access 凭据过期时间（毫秒）',
  `previous_access_fingerprint` VARCHAR(64) NOT NULL DEFAULT '' COMMENT '上一枚 access 摘要，宽限期回放用',
  `previous_access_expires_at` BIGINT NOT NULL DEFAULT 0 COMMENT '上一枚 access 宽限截止（毫秒）',
  `previous_refresh_fingerprint` VARCHAR(64) NOT NULL DEFAULT '' COMMENT '刚被消费的 refresh 摘要，宽限期回放用',
  `previous_refresh_valid_until` BIGINT NOT NULL DEFAULT 0 COMMENT '上一枚 refresh 宽限截止（毫秒）',
  `device_id` VARCHAR(128) NULL COMMENT '终端设备标识；无设备会话为 NULL',
  `username` VARCHAR(64) NOT NULL DEFAULT '' COMMENT '账号名快照',
  `real_name` VARCHAR(64) NOT NULL DEFAULT '' COMMENT '姓名快照',
  `client_ip` VARCHAR(64) NOT NULL DEFAULT '' COMMENT '客户端地址快照',
  `user_agent` VARCHAR(512) NOT NULL DEFAULT '' COMMENT '客户端代理快照',
  PRIMARY KEY (`session_id`),
  -- 设备指针：同一账号 + 同一设备只允许一个当前会话，取代原 deviceKey 的 GET/SET 比对
  UNIQUE KEY `uk_session_user_device` (`user_id`, `device_id`),
  -- 在线列表与统计：按状态 + 绝对过期时间筛选
  KEY `idx_session_active` (`state`, `expires_at`),
  -- 按账号筛选（对应原 userIndex）
  KEY `idx_session_user` (`user_id`, `state`, `expires_at`),
  -- 按客户端地址筛选（对应原 ipIndex；原实现存 SHA-256，这里存明文以便索引可用）
  KEY `idx_session_ip` (`client_ip`, `state`, `expires_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='权威会话状态（跨重启存活）';
