-- Notification targets are polymorphic, so database foreign keys cannot cover USER and ROLE references.
-- Remove stale relations left by target deletion before service-level cleanup was introduced.
DELETE nt
FROM system_notification_target nt
JOIN system_notification n ON n.id = nt.notification_id
LEFT JOIN system_users u ON u.id = nt.target_id
WHERE n.target_type = 'USER'
  AND u.id IS NULL;

DELETE nt
FROM system_notification_target nt
JOIN system_notification n ON n.id = nt.notification_id
LEFT JOIN system_role r ON r.id = nt.target_id
WHERE n.target_type = 'ROLE'
  AND r.id IS NULL;

-- User notification state is private to a user and has no reason to outlive user deletion.
DELETE un
FROM system_user_notification un
LEFT JOIN system_users u ON u.id = un.user_id
WHERE u.id IS NULL;
