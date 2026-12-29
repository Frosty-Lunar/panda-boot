ALTER TABLE `system_dict_item`
  MODIFY COLUMN `dict_type_id` BIGINT NOT NULL COMMENT '字典类型ID',
  DROP INDEX `idx_system_dict_item_type_code_status_sort`,
  DROP COLUMN `type_code`,
  ADD CONSTRAINT `fk_system_dict_item_dict_type`
    FOREIGN KEY (`dict_type_id`) REFERENCES `system_dict_type` (`id`)
    ON UPDATE RESTRICT ON DELETE RESTRICT;
