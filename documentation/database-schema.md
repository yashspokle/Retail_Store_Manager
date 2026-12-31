# Database Schema — Sneha Sarees POS

Supports **PostgreSQL** (`db/migration/postgresql/`) and **MySQL 8+** (`db/migration/mysql/` via `mysql` Spring profile), managed exclusively with Flyway migrations (`backend/src/main/resources/db/migration/`).

## Conventions
- **Primary Keys**: `UUID` (native `UUID` on PostgreSQL, `BINARY(16)` on MySQL)
- **Monetary Amounts**: `NUMERIC(12,2)` / `DECIMAL(12,2)` (zero floating-point columns)
- **Percentages / Tax Rates**: `NUMERIC(5,2)` / `DECIMAL(5,2)`
- **Timestamps**: `TIMESTAMP WITH TIME ZONE` (`TIMESTAMPTZ` on PostgreSQL) / `DATETIME(6)` (on MySQL)
- **Soft Deletion**: `active` flags and `deleted_at` columns preserve historical references.

## Tables
| Domain | Tables |
|---|---|
| Store & Auth | `stores`, `users`, `user_sessions` |
| Catalog & Barcodes | `categories`, `products`, `product_variants`, `barcodes` |
| Inventory | `inventory`, `inventory_movements`, `stock_batches` |
| Customer & CRM | `customers`, `customer_loyalty`, `customer_service_tickets` |
| Loyalty | `loyalty_rules`, `discount_history` |
| Billing & Payments | `sales`, `sale_items`, `payments`, `invoices` |
| Returns | `sales_returns`, `sales_return_items` |
| Reporting, Settings & Audit | `daily_sales_summary`, `expenses`, `tax_configurations`, `store_settings`, `audit_logs` |

## Key Indexes & Constraints
- `uq_barcodes_store_value` + `idx_barcodes_lookup (store_id, barcode_value)` for O(log N) barcode scanning
- `uq_variants_store_sku` + `idx_variants_sku`
- `uq_customers_store_mobile` + `idx_customers_store_mobile`
- `uq_sales_store_invoice` & `uq_sales_store_idempotency`
- `idx_sales_store_date (store_id, sale_date)` for fast SQL report aggregations
