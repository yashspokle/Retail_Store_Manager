-- V2__seed_defaults.sql
-- Seeds default store placeholder, configurable settings, and ethnic wear categories.
-- Business policies (shop name, GST status/rates, loyalty rules, return policy) are placeholders
-- awaiting confirmation from the shop owner and can be updated from Owner Settings.

INSERT INTO stores (id, code, name, branch_name, address, phone, email, active, created_at, updated_at)
VALUES (
    '11111111-1111-1111-1111-111111111111',
    'MAIN-01',
    'Zari & Loom Ethnic Boutique (Configure Name)',
    'Main Showroom',
    'Showroom Address Pending Confirmation',
    '+91-0000000000',
    'contact@store-placeholder.local',
    TRUE,
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
);

INSERT INTO store_settings (
    id, store_id, shop_name, tagline, address, phone, email,
    gst_enabled, gstin, state_code, default_pricing_mode,
    allow_anonymous_billing, credit_payment_enabled,
    invoice_prefix, next_invoice_seq,
    return_policy, terms_and_conditions, receipt_footer_message, updated_at
) VALUES (
    '22222222-2222-2222-2222-222222222222',
    '11111111-1111-1111-1111-111111111111',
    'Zari & Loom Ethnic Boutique',
    'Fine Sarees, Bridal Lehengas & Traditional Weaves',
    'Address Pending Owner Confirmation',
    '+91-0000000000',
    'billing@store-placeholder.local',
    FALSE,
    NULL,
    '27',
    'INCLUSIVE',
    TRUE,
    FALSE,
    'ETH',
    1,
    'Exchange within 7 days with original tags & invoice (Placeholder - confirm with owner).',
    '1. Goods once sold are subject to store exchange policy. 2. Dry clean only for silk & embroidered garments.',
    'Dhanyavaad! Thank you for celebrating Indian heritage with us.',
    CURRENT_TIMESTAMP
);

INSERT INTO categories (id, store_id, name, description, display_order, active, created_at, updated_at) VALUES
('30000000-0000-0000-0000-000000000001', '11111111-1111-1111-1111-111111111111', 'Sarees', 'Banarasi, Kanjeevaram, Paithani, Chanderi & Designer Sarees', 1, TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('30000000-0000-0000-0000-000000000002', '11111111-1111-1111-1111-111111111111', 'Kurtis', 'Everyday cotton, Chikankari, Anarkali & festive kurtis', 2, TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('30000000-0000-0000-0000-000000000003', '11111111-1111-1111-1111-111111111111', 'Salwar Suits', 'Unstitched, semi-stitched & ready-to-wear salwar kameez sets', 3, TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('30000000-0000-0000-0000-000000000004', '11111111-1111-1111-1111-111111111111', 'Lehengas', 'Bridal, festive & reception lehenga cholis', 4, TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('30000000-0000-0000-0000-000000000005', '11111111-1111-1111-1111-111111111111', 'Dress Materials', 'Unstitched ethnic suit fabrics & dupattas', 5, TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('30000000-0000-0000-0000-000000000006', '11111111-1111-1111-1111-111111111111', 'Men''s Ethnic Wear', 'Kurta-pajama, sherwanis, Nehru jackets & bandhgalas', 6, TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('30000000-0000-0000-0000-000000000007', '11111111-1111-1111-1111-111111111111', 'Accessories', 'Dupattas, stoles, potli bags, brooches & ethnic footwear', 7, TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('30000000-0000-0000-0000-000000000008', '11111111-1111-1111-1111-111111111111', 'Other Clothing', 'Blouses, petticoats, kids ethnic & seasonal wear', 8, TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

-- Default configurable GST tax slabs (inactive/unapplied until owner enables GST)
INSERT INTO tax_configurations (id, store_id, name, hsn_code, gst_rate, tax_exempt, effective_from, active, created_at, updated_at) VALUES
('40000000-0000-0000-0000-000000000001', '11111111-1111-1111-1111-111111111111', 'Apparel Standard 5% (Placeholder)', '5007', 5.00, FALSE, DATE '2026-01-01', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('40000000-0000-0000-0000-000000000002', '11111111-1111-1111-1111-111111111111', 'Apparel Premium 12% (Placeholder)', '6204', 12.00, FALSE, DATE '2026-01-01', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('40000000-0000-0000-0000-000000000003', '11111111-1111-1111-1111-111111111111', 'Handloom / Exempt 0% (Placeholder)', '5208', 0.00, TRUE, DATE '2026-01-01', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);
