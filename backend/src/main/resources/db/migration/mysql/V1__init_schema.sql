-- V1__init_schema.sql (MySQL 8+)
-- Modular Monolithic Ethnic Retail POS Schema
-- Uses BINARY(16) for UUID primary/foreign keys, DECIMAL(12,2) for monetary values, DATETIME(6) for timestamps.

-- ==========================================
-- 1. STORE & AUTHENTICATION
-- ==========================================

CREATE TABLE stores (
    id BINARY(16) PRIMARY KEY,
    code VARCHAR(40) NOT NULL UNIQUE,
    name VARCHAR(200) NOT NULL,
    branch_name VARCHAR(150),
    address TEXT,
    phone VARCHAR(30),
    email VARCHAR(150),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE users (
    id BINARY(16) PRIMARY KEY,
    store_id BINARY(16) NOT NULL,
    username VARCHAR(80) NOT NULL UNIQUE,
    full_name VARCHAR(150) NOT NULL,
    email VARCHAR(150),
    phone VARCHAR(30),
    password_hash VARCHAR(255) NOT NULL,
    role VARCHAR(30) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    last_login_at DATETIME(6),
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT fk_users_store FOREIGN KEY (store_id) REFERENCES stores(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_users_store_id ON users(store_id);
CREATE INDEX idx_users_role ON users(role);

CREATE TABLE user_sessions (
    id BINARY(16) PRIMARY KEY,
    user_id BINARY(16) NOT NULL,
    refresh_token_hash VARCHAR(128) NOT NULL UNIQUE,
    expires_at DATETIME(6) NOT NULL,
    revoked BOOLEAN NOT NULL DEFAULT FALSE,
    revoked_at DATETIME(6),
    ip_address VARCHAR(64),
    user_agent VARCHAR(255),
    created_at DATETIME(6) NOT NULL,
    CONSTRAINT fk_user_sessions_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_user_sessions_user_id ON user_sessions(user_id);
CREATE INDEX idx_user_sessions_expires_at ON user_sessions(expires_at);

-- ==========================================
-- 2. PRODUCT MANAGEMENT
-- ==========================================

CREATE TABLE categories (
    id BINARY(16) PRIMARY KEY,
    store_id BINARY(16) NOT NULL,
    name VARCHAR(120) NOT NULL,
    description TEXT,
    display_order INTEGER NOT NULL DEFAULT 0,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT uq_categories_store_name UNIQUE (store_id, name),
    CONSTRAINT fk_categories_store FOREIGN KEY (store_id) REFERENCES stores(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_categories_store_id ON categories(store_id);

CREATE TABLE products (
    id BINARY(16) PRIMARY KEY,
    store_id BINARY(16) NOT NULL,
    category_id BINARY(16) NOT NULL,
    name VARCHAR(200) NOT NULL,
    brand VARCHAR(120),
    description TEXT,
    fabric VARCHAR(120),
    hsn_code VARCHAR(20),
    image_url VARCHAR(500),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    deleted_at DATETIME(6),
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT fk_products_store FOREIGN KEY (store_id) REFERENCES stores(id),
    CONSTRAINT fk_products_category FOREIGN KEY (category_id) REFERENCES categories(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_products_store_id ON products(store_id);
CREATE INDEX idx_products_category_id ON products(category_id);
CREATE INDEX idx_products_name ON products(name);

CREATE TABLE product_variants (
    id BINARY(16) PRIMARY KEY,
    store_id BINARY(16) NOT NULL,
    product_id BINARY(16) NOT NULL,
    sku VARCHAR(100) NOT NULL,
    colour VARCHAR(80),
    size VARCHAR(50),
    design_code VARCHAR(80),
    purchase_price DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    selling_price DECIMAL(12,2) NOT NULL,
    gst_rate DECIMAL(5,2) NOT NULL DEFAULT 0.00,
    tax_exempt BOOLEAN NOT NULL DEFAULT FALSE,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    deleted_at DATETIME(6),
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT uq_variants_store_sku UNIQUE (store_id, sku),
    CONSTRAINT fk_variants_store FOREIGN KEY (store_id) REFERENCES stores(id),
    CONSTRAINT fk_variants_product FOREIGN KEY (product_id) REFERENCES products(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_variants_product_id ON product_variants(product_id);
CREATE INDEX idx_variants_sku ON product_variants(sku);
CREATE INDEX idx_variants_store_id ON product_variants(store_id);

CREATE TABLE barcodes (
    id BINARY(16) PRIMARY KEY,
    store_id BINARY(16) NOT NULL,
    variant_id BINARY(16) NOT NULL,
    barcode_value VARCHAR(64) NOT NULL,
    barcode_type VARCHAR(20) NOT NULL,
    is_primary BOOLEAN NOT NULL DEFAULT FALSE,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME(6) NOT NULL,
    CONSTRAINT uq_barcodes_store_value UNIQUE (store_id, barcode_value),
    CONSTRAINT fk_barcodes_store FOREIGN KEY (store_id) REFERENCES stores(id),
    CONSTRAINT fk_barcodes_variant FOREIGN KEY (variant_id) REFERENCES product_variants(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_barcodes_lookup ON barcodes(store_id, barcode_value);
CREATE INDEX idx_barcodes_value ON barcodes(barcode_value);
CREATE INDEX idx_barcodes_variant_id ON barcodes(variant_id);

-- ==========================================
-- 3. INVENTORY MANAGEMENT
-- ==========================================

CREATE TABLE inventory (
    id BINARY(16) PRIMARY KEY,
    store_id BINARY(16) NOT NULL,
    variant_id BINARY(16) NOT NULL,
    quantity_on_hand INTEGER NOT NULL DEFAULT 0,
    reserved_quantity INTEGER NOT NULL DEFAULT 0,
    damaged_quantity INTEGER NOT NULL DEFAULT 0,
    low_stock_threshold INTEGER NOT NULL DEFAULT 5,
    version BIGINT NOT NULL DEFAULT 0,
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT uq_inventory_store_variant UNIQUE (store_id, variant_id),
    CONSTRAINT fk_inventory_store FOREIGN KEY (store_id) REFERENCES stores(id),
    CONSTRAINT fk_inventory_variant FOREIGN KEY (variant_id) REFERENCES product_variants(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_inventory_store_qty ON inventory(store_id, quantity_on_hand);

CREATE TABLE stock_batches (
    id BINARY(16) PRIMARY KEY,
    store_id BINARY(16) NOT NULL,
    variant_id BINARY(16) NOT NULL,
    batch_number VARCHAR(80) NOT NULL,
    supplier_name VARCHAR(150),
    quantity_received INTEGER NOT NULL,
    quantity_remaining INTEGER NOT NULL,
    unit_cost DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    received_at DATETIME(6) NOT NULL,
    notes TEXT,
    created_by BINARY(16),
    CONSTRAINT fk_batches_store FOREIGN KEY (store_id) REFERENCES stores(id),
    CONSTRAINT fk_batches_variant FOREIGN KEY (variant_id) REFERENCES product_variants(id) ON DELETE CASCADE,
    CONSTRAINT fk_batches_user FOREIGN KEY (created_by) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_stock_batches_variant ON stock_batches(variant_id);

CREATE TABLE inventory_movements (
    id BINARY(16) PRIMARY KEY,
    store_id BINARY(16) NOT NULL,
    variant_id BINARY(16) NOT NULL,
    batch_id BINARY(16),
    movement_type VARCHAR(20) NOT NULL,
    quantity_delta INTEGER NOT NULL,
    balance_after INTEGER NOT NULL,
    reference_type VARCHAR(40),
    reference_id BINARY(16),
    reason TEXT,
    created_by BINARY(16),
    created_at DATETIME(6) NOT NULL,
    CONSTRAINT fk_inv_mov_store FOREIGN KEY (store_id) REFERENCES stores(id),
    CONSTRAINT fk_inv_mov_variant FOREIGN KEY (variant_id) REFERENCES product_variants(id),
    CONSTRAINT fk_inv_mov_batch FOREIGN KEY (batch_id) REFERENCES stock_batches(id),
    CONSTRAINT fk_inv_mov_user FOREIGN KEY (created_by) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_inv_movements_store_variant ON inventory_movements(store_id, variant_id);
CREATE INDEX idx_inv_movements_created_at ON inventory_movements(created_at);

-- ==========================================
-- 4. CUSTOMER MANAGEMENT & CRM
-- ==========================================

CREATE TABLE customers (
    id BINARY(16) PRIMARY KEY,
    store_id BINARY(16) NOT NULL,
    name VARCHAR(150) NOT NULL,
    mobile_number VARCHAR(20) NOT NULL,
    email VARCHAR(150),
    address TEXT,
    registration_date DATETIME(6) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT uq_customers_store_mobile UNIQUE (store_id, mobile_number),
    CONSTRAINT fk_customers_store FOREIGN KEY (store_id) REFERENCES stores(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_customers_mobile ON customers(mobile_number);
CREATE INDEX idx_customers_store_mobile ON customers(store_id, mobile_number);

CREATE TABLE customer_loyalty (
    id BINARY(16) PRIMARY KEY,
    store_id BINARY(16) NOT NULL,
    customer_id BINARY(16) NOT NULL UNIQUE,
    completed_visits INTEGER NOT NULL DEFAULT 0,
    total_amount_spent DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    total_discount_availed DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    last_visit_date DATETIME(6),
    tier_label VARCHAR(50),
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT fk_cust_loyalty_store FOREIGN KEY (store_id) REFERENCES stores(id),
    CONSTRAINT fk_cust_loyalty_customer FOREIGN KEY (customer_id) REFERENCES customers(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_customer_loyalty_store ON customer_loyalty(store_id);

CREATE TABLE customer_service_tickets (
    id BINARY(16) PRIMARY KEY,
    store_id BINARY(16) NOT NULL,
    customer_id BINARY(16) NOT NULL,
    sale_id BINARY(16),
    ticket_number VARCHAR(40) NOT NULL UNIQUE,
    subject VARCHAR(200) NOT NULL,
    description TEXT NOT NULL,
    status VARCHAR(25) NOT NULL,
    priority VARCHAR(20) NOT NULL,
    resolution_notes TEXT,
    created_by BINARY(16),
    assigned_to BINARY(16),
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT fk_tickets_store FOREIGN KEY (store_id) REFERENCES stores(id),
    CONSTRAINT fk_tickets_customer FOREIGN KEY (customer_id) REFERENCES customers(id),
    CONSTRAINT fk_tickets_created_by FOREIGN KEY (created_by) REFERENCES users(id),
    CONSTRAINT fk_tickets_assigned_to FOREIGN KEY (assigned_to) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_tickets_customer_id ON customer_service_tickets(customer_id);
CREATE INDEX idx_tickets_store_status ON customer_service_tickets(store_id, status);

-- ==========================================
-- 5. LOYALTY & DISCOUNT ENGINE
-- ==========================================

CREATE TABLE loyalty_rules (
    id BINARY(16) PRIMARY KEY,
    store_id BINARY(16) NOT NULL,
    name VARCHAR(120) NOT NULL,
    min_completed_visits INTEGER NOT NULL,
    max_completed_visits INTEGER,
    discount_percentage DECIMAL(5,2) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    valid_from DATETIME(6),
    valid_until DATETIME(6),
    priority INTEGER NOT NULL DEFAULT 0,
    created_by BINARY(16),
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT fk_loyalty_rules_store FOREIGN KEY (store_id) REFERENCES stores(id),
    CONSTRAINT fk_loyalty_rules_user FOREIGN KEY (created_by) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_loyalty_rules_store_active ON loyalty_rules(store_id, active);

-- ==========================================
-- 6. BILLING, PAYMENTS & INVOICES
-- ==========================================

CREATE TABLE sales (
    id BINARY(16) PRIMARY KEY,
    store_id BINARY(16) NOT NULL,
    invoice_number VARCHAR(50) NOT NULL,
    idempotency_key VARCHAR(120) NOT NULL,
    customer_id BINARY(16),
    cashier_id BINARY(16) NOT NULL,
    status VARCHAR(25) NOT NULL,
    pricing_mode VARCHAR(20) NOT NULL,
    inter_state BOOLEAN NOT NULL DEFAULT FALSE,
    gross_amount DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    item_discount_amount DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    loyalty_discount_pct DECIMAL(5,2) NOT NULL DEFAULT 0.00,
    loyalty_discount_amount DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    manual_discount_pct DECIMAL(5,2) NOT NULL DEFAULT 0.00,
    manual_discount_amount DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    total_discount_amount DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    taxable_amount DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    cgst_amount DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    sgst_amount DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    igst_amount DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    total_tax_amount DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    net_payable_amount DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    paid_amount DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    notes TEXT,
    cancel_reason TEXT,
    cancelled_by BINARY(16),
    cancelled_at DATETIME(6),
    sale_date DATETIME(6) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT uq_sales_store_invoice UNIQUE (store_id, invoice_number),
    CONSTRAINT uq_sales_store_idempotency UNIQUE (store_id, idempotency_key),
    CONSTRAINT fk_sales_store FOREIGN KEY (store_id) REFERENCES stores(id),
    CONSTRAINT fk_sales_customer FOREIGN KEY (customer_id) REFERENCES customers(id),
    CONSTRAINT fk_sales_cashier FOREIGN KEY (cashier_id) REFERENCES users(id),
    CONSTRAINT fk_sales_cancelled_by FOREIGN KEY (cancelled_by) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_sales_store_date ON sales(store_id, sale_date);
CREATE INDEX idx_sales_sale_date ON sales(sale_date);
CREATE INDEX idx_sales_customer_id ON sales(customer_id);
CREATE INDEX idx_sales_cashier_id ON sales(cashier_id);
CREATE INDEX idx_sales_status ON sales(status);

CREATE TABLE sale_items (
    id BINARY(16) PRIMARY KEY,
    sale_id BINARY(16) NOT NULL,
    variant_id BINARY(16) NOT NULL,
    product_name_snapshot VARCHAR(200) NOT NULL,
    sku_snapshot VARCHAR(100) NOT NULL,
    colour_snapshot VARCHAR(80),
    size_snapshot VARCHAR(50),
    hsn_snapshot VARCHAR(20),
    barcode_snapshot VARCHAR(64),
    quantity INTEGER NOT NULL,
    unit_price_snapshot DECIMAL(12,2) NOT NULL,
    gst_rate_snapshot DECIMAL(5,2) NOT NULL DEFAULT 0.00,
    item_discount_amount DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    taxable_amount DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    cgst_amount DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    sgst_amount DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    igst_amount DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    total_tax_amount DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    line_total DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    CONSTRAINT fk_sale_items_sale FOREIGN KEY (sale_id) REFERENCES sales(id) ON DELETE CASCADE,
    CONSTRAINT fk_sale_items_variant FOREIGN KEY (variant_id) REFERENCES product_variants(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_sale_items_sale_id ON sale_items(sale_id);
CREATE INDEX idx_sale_items_variant_id ON sale_items(variant_id);

CREATE TABLE discount_history (
    id BINARY(16) PRIMARY KEY,
    store_id BINARY(16) NOT NULL,
    sale_id BINARY(16) NOT NULL,
    customer_id BINARY(16),
    loyalty_rule_id BINARY(16),
    original_discount_pct DECIMAL(5,2) NOT NULL DEFAULT 0.00,
    final_discount_pct DECIMAL(5,2) NOT NULL DEFAULT 0.00,
    discount_amount DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    is_manual_override BOOLEAN NOT NULL DEFAULT FALSE,
    override_reason TEXT,
    employee_id BINARY(16),
    created_at DATETIME(6) NOT NULL,
    CONSTRAINT fk_disc_hist_store FOREIGN KEY (store_id) REFERENCES stores(id),
    CONSTRAINT fk_disc_hist_sale FOREIGN KEY (sale_id) REFERENCES sales(id) ON DELETE CASCADE,
    CONSTRAINT fk_disc_hist_customer FOREIGN KEY (customer_id) REFERENCES customers(id),
    CONSTRAINT fk_disc_hist_rule FOREIGN KEY (loyalty_rule_id) REFERENCES loyalty_rules(id),
    CONSTRAINT fk_disc_hist_employee FOREIGN KEY (employee_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_discount_history_sale_id ON discount_history(sale_id);
CREATE INDEX idx_discount_history_store_date ON discount_history(store_id, created_at);

CREATE TABLE payments (
    id BINARY(16) PRIMARY KEY,
    store_id BINARY(16) NOT NULL,
    sale_id BINARY(16) NOT NULL,
    payment_method VARCHAR(25) NOT NULL,
    amount DECIMAL(12,2) NOT NULL,
    status VARCHAR(20) NOT NULL,
    transaction_reference VARCHAR(120),
    provider_name VARCHAR(80),
    provider_verified BOOLEAN NOT NULL DEFAULT FALSE,
    paid_at DATETIME(6),
    notes TEXT,
    created_by BINARY(16),
    created_at DATETIME(6) NOT NULL,
    CONSTRAINT fk_payments_store FOREIGN KEY (store_id) REFERENCES stores(id),
    CONSTRAINT fk_payments_sale FOREIGN KEY (sale_id) REFERENCES sales(id) ON DELETE CASCADE,
    CONSTRAINT fk_payments_user FOREIGN KEY (created_by) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_payments_sale_id ON payments(sale_id);
CREATE INDEX idx_payments_store_status ON payments(store_id, status);

CREATE TABLE invoices (
    id BINARY(16) PRIMARY KEY,
    store_id BINARY(16) NOT NULL,
    sale_id BINARY(16) NOT NULL UNIQUE,
    invoice_number VARCHAR(50) NOT NULL,
    snapshot_json MEDIUMTEXT NOT NULL,
    object_storage_path VARCHAR(500),
    reprint_count INTEGER NOT NULL DEFAULT 0,
    issued_at DATETIME(6) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    CONSTRAINT uq_invoices_store_number UNIQUE (store_id, invoice_number),
    CONSTRAINT fk_invoices_store FOREIGN KEY (store_id) REFERENCES stores(id),
    CONSTRAINT fk_invoices_sale FOREIGN KEY (sale_id) REFERENCES sales(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_invoices_sale_id ON invoices(sale_id);

-- ==========================================
-- 7. RETURNS & EXCHANGES
-- ==========================================

CREATE TABLE sales_returns (
    id BINARY(16) PRIMARY KEY,
    store_id BINARY(16) NOT NULL,
    original_sale_id BINARY(16) NOT NULL,
    return_number VARCHAR(50) NOT NULL,
    customer_id BINARY(16),
    processed_by BINARY(16) NOT NULL,
    total_refund_amount DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    refund_method VARCHAR(25) NOT NULL,
    refund_status VARCHAR(20) NOT NULL,
    reason TEXT NOT NULL,
    created_at DATETIME(6) NOT NULL,
    CONSTRAINT uq_returns_store_number UNIQUE (store_id, return_number),
    CONSTRAINT fk_returns_store FOREIGN KEY (store_id) REFERENCES stores(id),
    CONSTRAINT fk_returns_sale FOREIGN KEY (original_sale_id) REFERENCES sales(id),
    CONSTRAINT fk_returns_customer FOREIGN KEY (customer_id) REFERENCES customers(id),
    CONSTRAINT fk_returns_user FOREIGN KEY (processed_by) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_returns_sale_id ON sales_returns(original_sale_id);
CREATE INDEX idx_returns_store_date ON sales_returns(store_id, created_at);

CREATE TABLE sales_return_items (
    id BINARY(16) PRIMARY KEY,
    return_id BINARY(16) NOT NULL,
    sale_item_id BINARY(16) NOT NULL,
    variant_id BINARY(16) NOT NULL,
    quantity INTEGER NOT NULL,
    unit_refund_amount DECIMAL(12,2) NOT NULL,
    total_refund_amount DECIMAL(12,2) NOT NULL,
    stock_condition VARCHAR(20) NOT NULL,
    inspected BOOLEAN NOT NULL DEFAULT TRUE,
    notes TEXT,
    CONSTRAINT fk_ret_items_return FOREIGN KEY (return_id) REFERENCES sales_returns(id) ON DELETE CASCADE,
    CONSTRAINT fk_ret_items_sale_item FOREIGN KEY (sale_item_id) REFERENCES sale_items(id),
    CONSTRAINT fk_ret_items_variant FOREIGN KEY (variant_id) REFERENCES product_variants(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_return_items_return_id ON sales_return_items(return_id);

-- ==========================================
-- 8. REPORTING, SETTINGS & AUDIT LOGS
-- ==========================================

CREATE TABLE daily_sales_summary (
    id BINARY(16) PRIMARY KEY,
    store_id BINARY(16) NOT NULL,
    summary_date DATE NOT NULL,
    total_invoices INTEGER NOT NULL DEFAULT 0,
    gross_sales DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    total_discounts DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    total_tax DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    net_sales DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    cash_total DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    upi_total DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    card_total DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    other_total DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    products_sold INTEGER NOT NULL DEFAULT 0,
    total_refunds DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT uq_daily_summary_store_date UNIQUE (store_id, summary_date),
    CONSTRAINT fk_daily_summary_store FOREIGN KEY (store_id) REFERENCES stores(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE expenses (
    id BINARY(16) PRIMARY KEY,
    store_id BINARY(16) NOT NULL,
    category VARCHAR(100) NOT NULL,
    description TEXT,
    amount DECIMAL(12,2) NOT NULL,
    expense_date DATE NOT NULL,
    recorded_by BINARY(16),
    created_at DATETIME(6) NOT NULL,
    CONSTRAINT fk_expenses_store FOREIGN KEY (store_id) REFERENCES stores(id),
    CONSTRAINT fk_expenses_user FOREIGN KEY (recorded_by) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_expenses_store_date ON expenses(store_id, expense_date);

CREATE TABLE tax_configurations (
    id BINARY(16) PRIMARY KEY,
    store_id BINARY(16) NOT NULL,
    name VARCHAR(100) NOT NULL,
    hsn_code VARCHAR(20),
    gst_rate DECIMAL(5,2) NOT NULL,
    tax_exempt BOOLEAN NOT NULL DEFAULT FALSE,
    effective_from DATE NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT fk_tax_config_store FOREIGN KEY (store_id) REFERENCES stores(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_tax_config_store ON tax_configurations(store_id, active);

CREATE TABLE store_settings (
    id BINARY(16) PRIMARY KEY,
    store_id BINARY(16) NOT NULL UNIQUE,
    shop_name VARCHAR(200) NOT NULL,
    tagline VARCHAR(255),
    address TEXT,
    phone VARCHAR(30),
    email VARCHAR(150),
    gst_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    gstin VARCHAR(20),
    state_code VARCHAR(10),
    default_pricing_mode VARCHAR(20) NOT NULL DEFAULT 'INCLUSIVE',
    allow_anonymous_billing BOOLEAN NOT NULL DEFAULT TRUE,
    credit_payment_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    invoice_prefix VARCHAR(20) NOT NULL DEFAULT 'SS',
    next_invoice_seq BIGINT NOT NULL DEFAULT 1,
    return_policy TEXT,
    terms_and_conditions TEXT,
    receipt_footer_message TEXT,
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT fk_store_settings_store FOREIGN KEY (store_id) REFERENCES stores(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE audit_logs (
    id BINARY(16) PRIMARY KEY,
    store_id BINARY(16),
    user_id BINARY(16),
    username VARCHAR(100),
    action VARCHAR(80) NOT NULL,
    entity_type VARCHAR(80) NOT NULL,
    entity_id VARCHAR(100),
    old_values TEXT,
    new_values TEXT,
    ip_address VARCHAR(64),
    success BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME(6) NOT NULL,
    CONSTRAINT fk_audit_logs_store FOREIGN KEY (store_id) REFERENCES stores(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_audit_logs_store_created ON audit_logs(store_id, created_at);
CREATE INDEX idx_audit_logs_action ON audit_logs(action);
CREATE INDEX idx_audit_logs_user ON audit_logs(user_id);
