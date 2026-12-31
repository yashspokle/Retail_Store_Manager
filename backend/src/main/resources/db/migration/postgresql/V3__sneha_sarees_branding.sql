-- V3__sneha_sarees_branding.sql
-- Applies confirmed shop name and invoice prefix for Sneha Sarees.

UPDATE stores
SET name = 'Sneha Sarees',
    email = 'contact@snehasarees.local',
    updated_at = CURRENT_TIMESTAMP
WHERE id = '11111111-1111-1111-1111-111111111111';

UPDATE store_settings
SET shop_name = 'Sneha Sarees',
    tagline = 'Fine Sarees, Bridal Lehengas & Traditional Weaves',
    email = 'billing@snehasarees.local',
    invoice_prefix = 'SS',
    receipt_footer_message = 'Dhanyavaad! Thank you for shopping at Sneha Sarees.',
    updated_at = CURRENT_TIMESTAMP
WHERE store_id = '11111111-1111-1111-1111-111111111111';
