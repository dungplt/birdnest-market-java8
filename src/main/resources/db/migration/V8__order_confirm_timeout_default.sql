-- Orders that wait for the seller expire after 2 days. A value set by an admin stays.
UPDATE platform_setting SET setting_value = 2
WHERE setting_key = 'order_confirm_timeout_days' AND setting_value IS NULL;
