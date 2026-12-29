-- Druid StatView servlet is not part of the product monitoring surface.
-- Remove the previously seeded iframe/menu grants after disabling the servlet and dev proxy.
SET @druid_menu_id := (
  SELECT `id`
  FROM `system_menu`
  WHERE `path` = 'druid'
    AND `iframe_src` = '/druid/'
  ORDER BY `id`
  LIMIT 1
);

DELETE rm
FROM `system_role_menu` rm
JOIN `system_menu` m ON m.`id` = rm.`menu_id`
WHERE m.`id` = @druid_menu_id
   OR (m.`parent_id` = @druid_menu_id AND m.`permission` = 'monitor:druid:query');

DELETE FROM `system_menu`
WHERE `parent_id` = @druid_menu_id
  AND `permission` = 'monitor:druid:query';

DELETE FROM `system_menu`
WHERE `id` = @druid_menu_id;
