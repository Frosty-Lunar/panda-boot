CREATE TABLE IF NOT EXISTS `system_config` (
  `id` BIGINT NOT NULL COMMENT '主键',
  `config_key` VARCHAR(128) NOT NULL COMMENT '配置键',
  `config_value` VARCHAR(512) NOT NULL COMMENT '配置值',
  `description` VARCHAR(255) NULL COMMENT '配置说明',
  `creator` BIGINT NULL COMMENT '创建者',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updater` BIGINT NULL COMMENT '更新者',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_system_config_key` (`config_key`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='系统配置表';

-- 产品级 Redis 命名空间：业务缓存(CACHE)/短生命周期状态(STATE)/认证撤销(AUTH)/会话(session)统一由此派生。
-- 修改后需重启应用生效；改名后旧前缀下的键随 TTL 自然过期。
INSERT INTO `system_config` (`id`, `config_key`, `config_value`, `description`)
VALUES (1935000000000000001, 'product.namespace', 'PANDA', '产品级 Redis 命名空间前缀，各域 key 前缀统一派生');
