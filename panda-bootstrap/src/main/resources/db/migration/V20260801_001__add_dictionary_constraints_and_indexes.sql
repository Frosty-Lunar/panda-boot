-- Consolidate historical duplicate dictionary types before enforcing uniqueness.
UPDATE `system_dict_item` i
JOIN `system_dict_type` duplicate_type ON duplicate_type.`id` = i.`dict_type_id`
JOIN (
  SELECT `type_code`, MIN(`id`) AS `keep_id`
  FROM `system_dict_type`
  GROUP BY `type_code`
  HAVING COUNT(*) > 1
) keeper ON keeper.`type_code` = duplicate_type.`type_code`
SET i.`dict_type_id` = keeper.`keep_id`,
    i.`type_code` = keeper.`type_code`
WHERE duplicate_type.`id` <> keeper.`keep_id`;

-- Keep item type_code aligned with its owning dictionary type.
UPDATE `system_dict_item` i
JOIN `system_dict_type` t ON t.`id` = i.`dict_type_id`
SET i.`type_code` = t.`type_code`
WHERE i.`type_code` <> t.`type_code`;

-- Keep the earliest item if duplicate values existed under the same type.
DELETE duplicate_item
FROM `system_dict_item` duplicate_item
JOIN `system_dict_item` keeper
  ON keeper.`dict_type_id` = duplicate_item.`dict_type_id`
 AND keeper.`value` = duplicate_item.`value`
 AND keeper.`id` < duplicate_item.`id`;

DELETE duplicate_type
FROM `system_dict_type` duplicate_type
JOIN `system_dict_type` keeper
  ON keeper.`type_code` = duplicate_type.`type_code`
 AND keeper.`id` < duplicate_type.`id`;

ALTER TABLE `system_dict_type`
  ADD UNIQUE KEY `uk_system_dict_type_type_code` (`type_code`);

ALTER TABLE `system_dict_item`
  ADD UNIQUE KEY `uk_system_dict_item_type_value` (`dict_type_id`, `value`),
  ADD KEY `idx_system_dict_item_type_code_status_sort` (`type_code`, `status`, `sort`, `id`),
  ADD KEY `idx_system_dict_item_type_id_status_sort` (`dict_type_id`, `status`, `sort`, `id`),
  ADD KEY `idx_system_dict_item_status_sort` (`status`, `sort`, `id`, `dict_type_id`);
