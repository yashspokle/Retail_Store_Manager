-- V3__sneha_sarees_branding.sql (MySQL 8+)
-- Keeps Flyway migration history aligned with PostgreSQL V3.

UPDATE stores
SET name = 'Sneha Sarees',
    email = 'contact@snehasarees.local',
    updated_at = NOW(6)
WHERE id = X'11111111111111111111111111111111';

UPDATE store_settings
SET shop_name = 'Sneha Sarees',
    tagline = 'Fine Sarees, Bridal Lehengas & Traditional Weaves',
    email = 'billing@snehasarees.local',
    invoice_prefix = 'SS',
    receipt_footer_message = 'Dhanyavaad! Thank you for shopping at Sneha Sarees.',
    updated_at = NOW(6)
WHERE store_id = X'11111111111111111111111111111111';
