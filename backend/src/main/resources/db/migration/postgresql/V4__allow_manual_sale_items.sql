-- V4__allow_manual_sale_items.sql (PostgreSQL)
-- Allows unbarcoded manual items in sale_items and sales_return_items without a product_variants reference.

ALTER TABLE sale_items ALTER COLUMN variant_id DROP NOT NULL;
ALTER TABLE sales_return_items ALTER COLUMN variant_id DROP NOT NULL;
