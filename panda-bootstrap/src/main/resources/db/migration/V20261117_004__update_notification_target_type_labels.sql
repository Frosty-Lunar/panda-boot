-- 公告发布范围字典标签对齐 Panis 公告 UI（不包含「部门」维度，仅全体/角色/用户）
UPDATE system_dict_item i
JOIN system_dict_type t ON i.dict_type_id = t.id
SET i.label_zh_cn = CASE i.value
        WHEN 'ALL' THEN '全体人员'
        WHEN 'ROLE' THEN '指定角色'
        WHEN 'USER' THEN '指定用户'
        ELSE i.label_zh_cn
    END,
    i.label_en    = CASE i.value
        WHEN 'ALL' THEN 'All users'
        WHEN 'ROLE' THEN 'Specific roles'
        WHEN 'USER' THEN 'Specific users'
        ELSE i.label_en
    END,
    i.update_time = NOW()
WHERE t.type_code = 'notification_target_type'
  AND i.value IN ('ALL', 'ROLE', 'USER');
