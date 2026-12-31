# System Architecture — Ethnic Retail POS

## 1. Modular Monolithic Design
The backend is structured as a single Spring Boot 3 modular monolith (`com.ethnicretail`) backed by PostgreSQL 16 and Flyway migrations, eliminating distributed infrastructure overhead (no Kafka, Redis, or microservices) while enforcing clear module boundaries.

### Modules
- `security` & `auth`: Stateless JWT access tokens + rotated SHA-256 hashed refresh sessions (`user_sessions`), role-based authorization (`OWNER`, `MANAGER`, `CASHIER`).
- `store`: Multi-store-ready `stores`, configurable `store_settings` (shop branding, GST toggle, pricing mode, invoice prefix/sequence, anonymous billing, credit toggle), and `tax_configurations`.
- `product`: Categories, products (brand, fabric, HSN), and product variants (SKU, colour, size, design code, purchase/selling price, GST rate).
- `barcode`: Store-unique string barcodes preserving leading zeros (`EAN_13`, `EAN_8`, `UPC_A`, `CODE_128`), indexed fast scan lookup, unknown/ambiguous/inactive detection.
- `inventory`: Current stock balances (`inventory`) separated from immutable `inventory_movements` (`PURCHASE`, `SALE`, `RETURN`, `DAMAGE`, `ADJUSTMENT`, `TRANSFER`) and `stock_batches`, using `PESSIMISTIC_WRITE` row locks.
- `customer`: Store-scoped customer directory (unique mobile numbers), loyalty balances (`customer_loyalty`), and `customer_service_tickets`.
- `loyalty`: Configurable visit-threshold discount rules (`loyalty_rules`), server-side evaluation, and audited `discount_history`.
- `billing`: Idempotent transactional checkout (`idempotency_key`), server-computed totals/discounts/GST (`BigDecimal`), price snapshots (`sale_items`), and cancellations.
- `payment`: Split payments (`CASH`, `UPI`, `CARD`, `BANK_TRANSFER`, `CREDIT`), status tracking, and HMAC-SHA256 verified UPI provider callbacks.
- `invoice`: Immutable JSON snapshots (`invoices`) ensuring historical reprints remain identical, with OpenPDF rendering for A4 and 80mm thermal formats.
- `returns`: Return inspection (`RESALABLE` vs `DAMAGED`) and refund tracking without mutating or deleting original sales.
- `reporting`: Backend SQL/JPQL aggregations (`daily`, `weekly`, `monthly`, `yearly`, `breakdown`) with CSV/PDF export.
- `audit`: Append-only `audit_logs` capturing auth attempts, price edits, stock adjustments, discount overrides, cancellations, returns, staff changes, and store config updates.

## 2. Multi-Branch & Multi-Counter Scalability
Every core table carries a `store_id` foreign key and composite indexes (`(store_id, barcode_value)`, `(store_id, sku)`, `(store_id, mobile_number)`, `(store_id, sale_date)`), enabling future branch expansion and consolidated owner reporting without schema redesign.
