-- 修正 system_yes_no 字典:启用 "true"/"false" 项(前端布尔解析器的契约取值),
-- 停用误启用的 "1"/"0" 项 —— 后者会被解析成两个相同的 false,导致菜单表单
-- 是/否 单选组双选/双空,且提交值恒为 false
UPDATE system_dict_item di
JOIN system_dict_type dt ON dt.id = di.dict_type_id
SET di.status = 1
WHERE dt.type_code = 'system_yes_no'
  AND di.value IN ('0', '1')
  AND di.status = 0;

UPDATE system_dict_item di
JOIN system_dict_type dt ON dt.id = di.dict_type_id
SET di.status = 0
WHERE dt.type_code = 'system_yes_no'
  AND di.value IN ('true', 'false')
  AND di.status = 1;
