-- V4__allow_manual_sale_items.sql (MySQL 8+)
-- Allows unbarcoded manual items in sale_items and sales_return_items without a product_variants reference.

ALTER TABLE sale_items MODIFY variant_id BINARY(16) NULL;
ALTER TABLE sales_return_items MODIFY variant_id BINARY(16) NULL;
