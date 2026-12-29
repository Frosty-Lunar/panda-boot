-- Relation rows must not outlive either side of their relationship. Clean historical data first,
-- then let InnoDB protect direct writes and concurrent deletion paths as well.
DELETE ur
FROM system_user_role ur
LEFT JOIN system_users u ON u.id = ur.user_id
WHERE u.id IS NULL;

DELETE ur
FROM system_user_role ur
LEFT JOIN system_role r ON r.id = ur.role_id
WHERE r.id IS NULL;

DELETE rm
FROM system_role_menu rm
LEFT JOIN system_role r ON r.id = rm.role_id
WHERE r.id IS NULL;

DELETE rm
FROM system_role_menu rm
LEFT JOIN system_menu m ON m.id = rm.menu_id
WHERE m.id IS NULL;

DELETE un
FROM system_user_notification un
LEFT JOIN system_users u ON u.id = un.user_id
WHERE u.id IS NULL;

ALTER TABLE system_user_role
  ADD CONSTRAINT fk_system_user_role_user
    FOREIGN KEY (user_id) REFERENCES system_users (id)
    ON UPDATE RESTRICT ON DELETE CASCADE,
  ADD CONSTRAINT fk_system_user_role_role
    FOREIGN KEY (role_id) REFERENCES system_role (id)
    ON UPDATE RESTRICT ON DELETE CASCADE;

ALTER TABLE system_role_menu
  ADD CONSTRAINT fk_system_role_menu_role
    FOREIGN KEY (role_id) REFERENCES system_role (id)
    ON UPDATE RESTRICT ON DELETE CASCADE,
  ADD CONSTRAINT fk_system_role_menu_menu
    FOREIGN KEY (menu_id) REFERENCES system_menu (id)
    ON UPDATE RESTRICT ON DELETE CASCADE;

ALTER TABLE system_user_notification
  ADD CONSTRAINT fk_system_user_notification_user
    FOREIGN KEY (user_id) REFERENCES system_users (id)
    ON UPDATE RESTRICT ON DELETE CASCADE;
