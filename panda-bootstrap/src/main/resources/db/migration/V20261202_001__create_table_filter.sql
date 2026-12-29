-- 表格筛选：字段配置（表格级，所有用户共用）与个人视图（按用户保存）。
--
-- 设计要点：
-- 1. 字段配置以 tableKey + fieldKey 唯一，column 存数据库列名；
--    字段是否可用以代码注册（FilterTableSchema）为准，本表只能在其基础上调整展示与操作符。
-- 2. 个人视图的 view_config 存 JSON：{visibleFieldKeys, filter, sorting}，schema 版本化以便后续演进。
-- 3. 视图只能属于创建者本人；默认视图每个用户每张表最多一个（唯一索引 + 服务层保证）。

CREATE TABLE IF NOT EXISTS `system_table_filter_field` (
  `id` BIGINT NOT NULL COMMENT '主键',
  `table_key` VARCHAR(128) NOT NULL COMMENT '表格标识，前端与后端一致',
  `field_key` VARCHAR(64) NOT NULL COMMENT '字段标识',
  `label` VARCHAR(64) NOT NULL COMMENT '展示名称（可覆盖代码注册的默认值）',
  `column_name` VARCHAR(64) NOT NULL COMMENT '数据库列名',
  `value_kind` VARCHAR(16) NOT NULL COMMENT '值类型：TEXT/NUMBER/BOOLEAN/DATE/DATETIME/DICT',
  `allowed_operators` VARCHAR(512) NOT NULL DEFAULT '' COMMENT '允许的操作符，逗号分隔',
  `default_operator` VARCHAR(32) NOT NULL DEFAULT 'EQ' COMMENT '基础筛选使用的默认操作符',
  `dict_type` VARCHAR(64) NOT NULL DEFAULT '' COMMENT '下拉选项字典类型',
  `basic_bar_visible` TINYINT NOT NULL DEFAULT 0 COMMENT '是否显示在基础筛选栏',
  `basic_bar_pinned` TINYINT NOT NULL DEFAULT 0 COMMENT '是否固定（不可移除）',
  `basic_bar_width` INT NOT NULL DEFAULT 2 COMMENT '基础栏宽度（12 栅格）',
  `basic_bar_max_width` INT NOT NULL DEFAULT 3 COMMENT '基础栏最大宽度',
  `query_required` TINYINT NOT NULL DEFAULT 0 COMMENT '是否必备查询（未填写完整不查询）',
  `sortable` TINYINT NOT NULL DEFAULT 1 COMMENT '是否允许排序',
  `enabled` TINYINT NOT NULL DEFAULT 1 COMMENT '是否开放给用户筛选',
  `sort_order` INT NOT NULL DEFAULT 0 COMMENT '排序值',
  `creator` BIGINT NULL COMMENT '创建人',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updater` BIGINT NULL COMMENT '更新人',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_table_filter_field` (`table_key`, `field_key`),
  KEY `idx_table_filter_field_table` (`table_key`, `sort_order`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='表格筛选字段配置';

CREATE TABLE IF NOT EXISTS `system_table_filter_view` (
  `id` BIGINT NOT NULL COMMENT '主键',
  `owner_id` BIGINT NOT NULL COMMENT '所属用户',
  `table_key` VARCHAR(128) NOT NULL COMMENT '表格标识',
  `name` VARCHAR(64) NOT NULL COMMENT '视图名称',
  `view_type` VARCHAR(16) NOT NULL DEFAULT 'BASIC' COMMENT '视图类型：BASIC 基础 / ADVANCED 高级',
  `view_config` JSON NOT NULL COMMENT '视图配置：visibleFieldKeys / filter / sorting',
  `schema_version` INT NOT NULL DEFAULT 1 COMMENT '配置结构版本',
  `default_flag` TINYINT NOT NULL DEFAULT 0 COMMENT '是否默认视图',
  `sort_order` INT NOT NULL DEFAULT 0 COMMENT '排序值',
  `version` INT NOT NULL DEFAULT 1 COMMENT '乐观锁版本号',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_table_filter_view_name` (`owner_id`, `table_key`, `name`),
  KEY `idx_table_filter_view_owner` (`owner_id`, `table_key`, `default_flag`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='表格筛选个人视图';

-- 每个用户每张表最多一个默认视图：通过生成列 + 唯一索引保证。
SET @col_exists := (
  SELECT COUNT(*) FROM `information_schema`.`COLUMNS`
  WHERE `TABLE_SCHEMA` = DATABASE()
    AND `TABLE_NAME` = 'system_table_filter_view'
    AND `COLUMN_NAME` = 'default_key'
);
SET @ddl := IF(
  @col_exists = 0,
  'ALTER TABLE `system_table_filter_view` ADD COLUMN `default_key` BIGINT GENERATED ALWAYS AS (IF(`default_flag` = 1, `owner_id`, NULL)) STORED COMMENT ''默认视图唯一性辅助列''',
  'SELECT 1'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @idx_exists := (
  SELECT COUNT(*) FROM `information_schema`.`STATISTICS`
  WHERE `TABLE_SCHEMA` = DATABASE()
    AND `TABLE_NAME` = 'system_table_filter_view'
    AND `INDEX_NAME` = 'uk_table_filter_view_default'
);
SET @ddl := IF(
  @idx_exists = 0,
  'ALTER TABLE `system_table_filter_view` ADD UNIQUE KEY `uk_table_filter_view_default` (`table_key`, `default_key`)',
  'SELECT 1'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 用户管理页的初始字段配置：字段集合与筛选能力与参考站保持一致。
INSERT INTO `system_table_filter_field`
  (`id`, `table_key`, `field_key`, `label`, `column_name`, `value_kind`, `allowed_operators`, `default_operator`,
   `dict_type`, `basic_bar_visible`, `basic_bar_pinned`, `basic_bar_width`, `basic_bar_max_width`,
   `query_required`, `sortable`, `enabled`, `sort_order`)
SELECT
  2026120100001, 'system.user', 'username', '用户名', 'username', 'TEXT',
  'EQ,NE,CONTAINS,NOT_CONTAINS,STARTS_WITH,ENDS_WITH,IS_NULL,IS_NOT_NULL', 'CONTAINS',
  '', 1, 1, 2, 3, 0, 1, 1, 1
WHERE NOT EXISTS (
  SELECT 1 FROM `system_table_filter_field`
  WHERE `table_key` = 'system.user' AND `field_key` = 'username'
);

INSERT INTO `system_table_filter_field`
  (`id`, `table_key`, `field_key`, `label`, `column_name`, `value_kind`, `allowed_operators`, `default_operator`,
   `dict_type`, `basic_bar_visible`, `basic_bar_pinned`, `basic_bar_width`, `basic_bar_max_width`,
   `query_required`, `sortable`, `enabled`, `sort_order`)
SELECT
  2026120100002, 'system.user', 'realName', '姓名', 'real_name', 'TEXT',
  'EQ,NE,CONTAINS,NOT_CONTAINS,STARTS_WITH,ENDS_WITH,IS_NULL,IS_NOT_NULL', 'CONTAINS',
  '', 1, 0, 2, 3, 0, 1, 1, 2
WHERE NOT EXISTS (
  SELECT 1 FROM `system_table_filter_field`
  WHERE `table_key` = 'system.user' AND `field_key` = 'realName'
);

INSERT INTO `system_table_filter_field`
  (`id`, `table_key`, `field_key`, `label`, `column_name`, `value_kind`, `allowed_operators`, `default_operator`,
   `dict_type`, `basic_bar_visible`, `basic_bar_pinned`, `basic_bar_width`, `basic_bar_max_width`,
   `query_required`, `sortable`, `enabled`, `sort_order`)
SELECT
  2026120100003, 'system.user', 'mobile', '手机号', 'mobile', 'TEXT',
  'EQ,NE,CONTAINS,NOT_CONTAINS,STARTS_WITH,ENDS_WITH,IS_NULL,IS_NOT_NULL', 'CONTAINS',
  '', 1, 0, 2, 3, 0, 1, 1, 3
WHERE NOT EXISTS (
  SELECT 1 FROM `system_table_filter_field`
  WHERE `table_key` = 'system.user' AND `field_key` = 'mobile'
);

INSERT INTO `system_table_filter_field`
  (`id`, `table_key`, `field_key`, `label`, `column_name`, `value_kind`, `allowed_operators`, `default_operator`,
   `dict_type`, `basic_bar_visible`, `basic_bar_pinned`, `basic_bar_width`, `basic_bar_max_width`,
   `query_required`, `sortable`, `enabled`, `sort_order`)
SELECT
  2026120100004, 'system.user', 'email', '邮箱', 'email', 'TEXT',
  'EQ,NE,CONTAINS,NOT_CONTAINS,STARTS_WITH,ENDS_WITH,IS_NULL,IS_NOT_NULL', 'CONTAINS',
  '', 0, 0, 2, 3, 0, 1, 1, 4
WHERE NOT EXISTS (
  SELECT 1 FROM `system_table_filter_field`
  WHERE `table_key` = 'system.user' AND `field_key` = 'email'
);

INSERT INTO `system_table_filter_field`
  (`id`, `table_key`, `field_key`, `label`, `column_name`, `value_kind`, `allowed_operators`, `default_operator`,
   `dict_type`, `basic_bar_visible`, `basic_bar_pinned`, `basic_bar_width`, `basic_bar_max_width`,
   `query_required`, `sortable`, `enabled`, `sort_order`)
SELECT
  2026120100005, 'system.user', 'status', '状态', 'status', 'DICT',
  'EQ,NE,IN,NOT_IN,IS_NULL,IS_NOT_NULL', 'EQ',
  'common_status', 1, 0, 2, 3, 0, 1, 1, 5
WHERE NOT EXISTS (
  SELECT 1 FROM `system_table_filter_field`
  WHERE `table_key` = 'system.user' AND `field_key` = 'status'
);

INSERT INTO `system_table_filter_field`
  (`id`, `table_key`, `field_key`, `label`, `column_name`, `value_kind`, `allowed_operators`, `default_operator`,
   `dict_type`, `basic_bar_visible`, `basic_bar_pinned`, `basic_bar_width`, `basic_bar_max_width`,
   `query_required`, `sortable`, `enabled`, `sort_order`)
SELECT
  2026120100006, 'system.user', 'sex', '性别', 'sex', 'DICT',
  'EQ,NE,IN,NOT_IN,IS_NULL,IS_NOT_NULL', 'EQ',
  'system_user_sex', 0, 0, 2, 3, 0, 1, 1, 6
WHERE NOT EXISTS (
  SELECT 1 FROM `system_table_filter_field`
  WHERE `table_key` = 'system.user' AND `field_key` = 'sex'
);

INSERT INTO `system_table_filter_field`
  (`id`, `table_key`, `field_key`, `label`, `column_name`, `value_kind`, `allowed_operators`, `default_operator`,
   `dict_type`, `basic_bar_visible`, `basic_bar_pinned`, `basic_bar_width`, `basic_bar_max_width`,
   `query_required`, `sortable`, `enabled`, `sort_order`)
SELECT
  2026120100007, 'system.user', 'createTime', '创建时间', 'create_time', 'DATETIME',
  'EQ,NE,GT,GTE,LT,LTE,BETWEEN,NOT_BETWEEN,IS_NULL,IS_NOT_NULL', 'BETWEEN',
  '', 1, 0, 3, 4, 0, 1, 1, 7
WHERE NOT EXISTS (
  SELECT 1 FROM `system_table_filter_field`
  WHERE `table_key` = 'system.user' AND `field_key` = 'createTime'
);

INSERT INTO `system_table_filter_field`
  (`id`, `table_key`, `field_key`, `label`, `column_name`, `value_kind`, `allowed_operators`, `default_operator`,
   `dict_type`, `basic_bar_visible`, `basic_bar_pinned`, `basic_bar_width`, `basic_bar_max_width`,
   `query_required`, `sortable`, `enabled`, `sort_order`)
SELECT
  2026120100008, 'system.user', 'loginTime', '最近登录', 'login_time', 'DATETIME',
  'EQ,NE,GT,GTE,LT,LTE,BETWEEN,NOT_BETWEEN,IS_NULL,IS_NOT_NULL', 'BETWEEN',
  '', 0, 0, 3, 4, 0, 1, 1, 8
WHERE NOT EXISTS (
  SELECT 1 FROM `system_table_filter_field`
  WHERE `table_key` = 'system.user' AND `field_key` = 'loginTime'
);
