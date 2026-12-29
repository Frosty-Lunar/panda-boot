-- `lucide:folder-cloud` is not a valid Iconify/Lucide icon and renders blank.
UPDATE `system_menu`
SET `icon` = 'lucide:folder-open',
    `update_time` = NOW()
WHERE `type` = 2
  AND `icon` = 'lucide:folder-cloud'
  AND (
    (`name` = 'SystemFileCenter' AND `path` IN ('file-center', '/system/file-center'))
    OR `component` IN ('system/file-center/index', '/system/file-center/index')
  );