-- V2__seed_defaults.sql (MySQL 8+)
-- Seeds default store, configurable settings, ethnic wear categories, and placeholder GST slabs.

INSERT INTO stores (id, code, name, branch_name, address, phone, email, active, created_at, updated_at)
VALUES (
    X'11111111111111111111111111111111',
    'MAIN-01',
    'Sneha Sarees',
    'Main Showroom',
    'Showroom Address Pending Confirmation',
    '+91-0000000000',
    'contact@snehasarees.local',
    TRUE,
    NOW(6),
    NOW(6)
);

INSERT INTO store_settings (
    id, store_id, shop_name, tagline, address, phone, email,
    gst_enabled, gstin, state_code, default_pricing_mode,
    allow_anonymous_billing, credit_payment_enabled,
    invoice_prefix, next_invoice_seq,
    return_policy, terms_and_conditions, receipt_footer_message, updated_at
) VALUES (
    X'22222222222222222222222222222222',
    X'11111111111111111111111111111111',
    'Sneha Sarees',
    'Fine Sarees, Bridal Lehengas & Traditional Weaves',
    'Address Pending Owner Confirmation',
    '+91-0000000000',
    'billing@snehasarees.local',
    FALSE,
    NULL,
    '27',
    'INCLUSIVE',
    TRUE,
    FALSE,
    'SS',
    1,
    'Exchange within 7 days with original tags & invoice (Placeholder - confirm with owner).',
    '1. Goods once sold are subject to store exchange policy. 2. Dry clean only for silk & embroidered garments.',
    'Dhanyavaad! Thank you for shopping at Sneha Sarees.',
    NOW(6)
);

INSERT INTO categories (id, store_id, name, description, display_order, active, created_at, updated_at) VALUES
(X'30000000000000000000000000000001', X'11111111111111111111111111111111', 'Sarees', 'Banarasi, Kanjeevaram, Paithani, Chanderi & Designer Sarees', 1, TRUE, NOW(6), NOW(6)),
(X'30000000000000000000000000000002', X'11111111111111111111111111111111', 'Kurtis', 'Everyday cotton, Chikankari, Anarkali & festive kurtis', 2, TRUE, NOW(6), NOW(6)),
(X'30000000000000000000000000000003', X'11111111111111111111111111111111', 'Salwar Suits', 'Unstitched, semi-stitched & ready-to-wear salwar kameez sets', 3, TRUE, NOW(6), NOW(6)),
(X'30000000000000000000000000000004', X'11111111111111111111111111111111', 'Lehengas', 'Bridal, festive & reception lehenga cholis', 4, TRUE, NOW(6), NOW(6)),
(X'30000000000000000000000000000005', X'11111111111111111111111111111111', 'Dress Materials', 'Unstitched ethnic suit fabrics & dupattas', 5, TRUE, NOW(6), NOW(6)),
(X'30000000000000000000000000000006', X'11111111111111111111111111111111', 'Men''s Ethnic Wear', 'Kurta-pajama, sherwanis, Nehru jackets & bandhgalas', 6, TRUE, NOW(6), NOW(6)),
(X'30000000000000000000000000000007', X'11111111111111111111111111111111', 'Accessories', 'Dupattas, stoles, potli bags, brooches & ethnic footwear', 7, TRUE, NOW(6), NOW(6)),
(X'30000000000000000000000000000008', X'11111111111111111111111111111111', 'Other Clothing', 'Blouses, petticoats, kids ethnic & seasonal wear', 8, TRUE, NOW(6), NOW(6));

INSERT INTO tax_configurations (id, store_id, name, hsn_code, gst_rate, tax_exempt, effective_from, active, created_at, updated_at) VALUES
(X'40000000000000000000000000000001', X'11111111111111111111111111111111', 'Apparel Standard 5% (Placeholder)', '5007', 5.00, FALSE, DATE '2026-01-01', TRUE, NOW(6), NOW(6)),
(X'40000000000000000000000000000002', X'11111111111111111111111111111111', 'Apparel Premium 12% (Placeholder)', '6204', 12.00, FALSE, DATE '2026-01-01', TRUE, NOW(6), NOW(6)),
(X'40000000000000000000000000000003', X'11111111111111111111111111111111', 'Handloom / Exempt 0% (Placeholder)', '5208', 0.00, TRUE, DATE '2026-01-01', TRUE, NOW(6), NOW(6));
