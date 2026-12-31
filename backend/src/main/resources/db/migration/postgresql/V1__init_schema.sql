-- V1__init_schema.sql
-- Modular Monolithic Ethnic Retail POS Schema
-- Uses UUID primary keys, NUMERIC(12,2) for monetary values, TIMESTAMP WITH TIME ZONE for timestamps.

-- ==========================================
-- 1. STORE & AUTHENTICATION
-- ==========================================

CREATE TABLE stores (
    id UUID PRIMARY KEY,
    code VARCHAR(40) NOT NULL UNIQUE,
    name VARCHAR(200) NOT NULL,
    branch_name VARCHAR(150),
    address TEXT,
    phone VARCHAR(30),
    email VARCHAR(150),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE users (
    id UUID PRIMARY KEY,
    store_id UUID NOT NULL REFERENCES stores(id),
    username VARCHAR(80) NOT NULL UNIQUE,
    full_name VARCHAR(150) NOT NULL,
    email VARCHAR(150),
    phone VARCHAR(30),
    password_hash VARCHAR(255) NOT NULL,
    role VARCHAR(30) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    last_login_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_users_store_id ON users(store_id);
CREATE INDEX idx_users_role ON users(role);

CREATE TABLE user_sessions (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    refresh_token_hash VARCHAR(128) NOT NULL UNIQUE,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    revoked BOOLEAN NOT NULL DEFAULT FALSE,
    revoked_at TIMESTAMP WITH TIME ZONE,
    ip_address VARCHAR(64),
    user_agent VARCHAR(255),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_user_sessions_user_id ON user_sessions(user_id);
CREATE INDEX idx_user_sessions_expires_at ON user_sessions(expires_at);

-- ==========================================
-- 2. PRODUCT MANAGEMENT
-- ==========================================

CREATE TABLE categories (
    id UUID PRIMARY KEY,
    store_id UUID NOT NULL REFERENCES stores(id),
    name VARCHAR(120) NOT NULL,
    description TEXT,
    display_order INTEGER NOT NULL DEFAULT 0,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_categories_store_name UNIQUE (store_id, name)
);

CREATE INDEX idx_categories_store_id ON categories(store_id);

CREATE TABLE products (
    id UUID PRIMARY KEY,
    store_id UUID NOT NULL REFERENCES stores(id),
    category_id UUID NOT NULL REFERENCES categories(id),
    name VARCHAR(200) NOT NULL,
    brand VARCHAR(120),
    description TEXT,
    fabric VARCHAR(120),
    hsn_code VARCHAR(20),
    image_url VARCHAR(500),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    deleted_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_products_store_id ON products(store_id);
CREATE INDEX idx_products_category_id ON products(category_id);
CREATE INDEX idx_products_name ON products(name);

CREATE TABLE product_variants (
    id UUID PRIMARY KEY,
    store_id UUID NOT NULL REFERENCES stores(id),
    product_id UUID NOT NULL REFERENCES products(id) ON DELETE CASCADE,
    sku VARCHAR(100) NOT NULL,
    colour VARCHAR(80),
    size VARCHAR(50),
    design_code VARCHAR(80),
    purchase_price NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    selling_price NUMERIC(12,2) NOT NULL,
    gst_rate NUMERIC(5,2) NOT NULL DEFAULT 0.00,
    tax_exempt BOOLEAN NOT NULL DEFAULT FALSE,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    deleted_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_variants_store_sku UNIQUE (store_id, sku)
);

CREATE INDEX idx_variants_product_id ON product_variants(product_id);
CREATE INDEX idx_variants_sku ON product_variants(sku);
CREATE INDEX idx_variants_store_id ON product_variants(store_id);

CREATE TABLE barcodes (
    id UUID PRIMARY KEY,
    store_id UUID NOT NULL REFERENCES stores(id),
    variant_id UUID NOT NULL REFERENCES product_variants(id) ON DELETE CASCADE,
    barcode_value VARCHAR(64) NOT NULL,
    barcode_type VARCHAR(20) NOT NULL,
    is_primary BOOLEAN NOT NULL DEFAULT FALSE,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_barcodes_store_value UNIQUE (store_id, barcode_value)
);

CREATE INDEX idx_barcodes_lookup ON barcodes(store_id, barcode_value);
CREATE INDEX idx_barcodes_value ON barcodes(barcode_value);
CREATE INDEX idx_barcodes_variant_id ON barcodes(variant_id);

-- ==========================================
-- 3. INVENTORY MANAGEMENT
-- ==========================================

CREATE TABLE inventory (
    id UUID PRIMARY KEY,
    store_id UUID NOT NULL REFERENCES stores(id),
    variant_id UUID NOT NULL REFERENCES product_variants(id) ON DELETE CASCADE,
    quantity_on_hand INTEGER NOT NULL DEFAULT 0,
    reserved_quantity INTEGER NOT NULL DEFAULT 0,
    damaged_quantity INTEGER NOT NULL DEFAULT 0,
    low_stock_threshold INTEGER NOT NULL DEFAULT 5,
    version BIGINT NOT NULL DEFAULT 0,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_inventory_store_variant UNIQUE (store_id, variant_id)
);

CREATE INDEX idx_inventory_store_qty ON inventory(store_id, quantity_on_hand);

CREATE TABLE stock_batches (
    id UUID PRIMARY KEY,
    store_id UUID NOT NULL REFERENCES stores(id),
    variant_id UUID NOT NULL REFERENCES product_variants(id) ON DELETE CASCADE,
    batch_number VARCHAR(80) NOT NULL,
    supplier_name VARCHAR(150),
    quantity_received INTEGER NOT NULL,
    quantity_remaining INTEGER NOT NULL,
    unit_cost NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    received_at TIMESTAMP WITH TIME ZONE NOT NULL,
    notes TEXT,
    created_by UUID REFERENCES users(id)
);

CREATE INDEX idx_stock_batches_variant ON stock_batches(variant_id);

CREATE TABLE inventory_movements (
    id UUID PRIMARY KEY,
    store_id UUID NOT NULL REFERENCES stores(id),
    variant_id UUID NOT NULL REFERENCES product_variants(id),
    batch_id UUID REFERENCES stock_batches(id),
    movement_type VARCHAR(20) NOT NULL,
    quantity_delta INTEGER NOT NULL,
    balance_after INTEGER NOT NULL,
    reference_type VARCHAR(40),
    reference_id UUID,
    reason TEXT,
    created_by UUID REFERENCES users(id),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_inv_movements_store_variant ON inventory_movements(store_id, variant_id);
CREATE INDEX idx_inv_movements_created_at ON inventory_movements(created_at);

-- ==========================================
-- 4. CUSTOMER MANAGEMENT & CRM
-- ==========================================

CREATE TABLE customers (
    id UUID PRIMARY KEY,
    store_id UUID NOT NULL REFERENCES stores(id),
    name VARCHAR(150) NOT NULL,
    mobile_number VARCHAR(20) NOT NULL,
    email VARCHAR(150),
    address TEXT,
    registration_date TIMESTAMP WITH TIME ZONE NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_customers_store_mobile UNIQUE (store_id, mobile_number)
);

CREATE INDEX idx_customers_mobile ON customers(mobile_number);
CREATE INDEX idx_customers_store_mobile ON customers(store_id, mobile_number);

CREATE TABLE customer_loyalty (
    id UUID PRIMARY KEY,
    store_id UUID NOT NULL REFERENCES stores(id),
    customer_id UUID NOT NULL UNIQUE REFERENCES customers(id) ON DELETE CASCADE,
    completed_visits INTEGER NOT NULL DEFAULT 0,
    total_amount_spent NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    total_discount_availed NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    last_visit_date TIMESTAMP WITH TIME ZONE,
    tier_label VARCHAR(50),
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_customer_loyalty_store ON customer_loyalty(store_id);

CREATE TABLE customer_service_tickets (
    id UUID PRIMARY KEY,
    store_id UUID NOT NULL REFERENCES stores(id),
    customer_id UUID NOT NULL REFERENCES customers(id),
    sale_id UUID,
    ticket_number VARCHAR(40) NOT NULL UNIQUE,
    subject VARCHAR(200) NOT NULL,
    description TEXT NOT NULL,
    status VARCHAR(25) NOT NULL,
    priority VARCHAR(20) NOT NULL,
    resolution_notes TEXT,
    created_by UUID REFERENCES users(id),
    assigned_to UUID REFERENCES users(id),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_tickets_customer_id ON customer_service_tickets(customer_id);
CREATE INDEX idx_tickets_store_status ON customer_service_tickets(store_id, status);

-- ==========================================
-- 5. LOYALTY & DISCOUNT ENGINE
-- ==========================================

CREATE TABLE loyalty_rules (
    id UUID PRIMARY KEY,
    store_id UUID NOT NULL REFERENCES stores(id),
    name VARCHAR(120) NOT NULL,
    min_completed_visits INTEGER NOT NULL,
    max_completed_visits INTEGER,
    discount_percentage NUMERIC(5,2) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    valid_from TIMESTAMP WITH TIME ZONE,
    valid_until TIMESTAMP WITH TIME ZONE,
    priority INTEGER NOT NULL DEFAULT 0,
    created_by UUID REFERENCES users(id),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_loyalty_rules_store_active ON loyalty_rules(store_id, active);

-- ==========================================
-- 6. BILLING, PAYMENTS & INVOICES
-- ==========================================

CREATE TABLE sales (
    id UUID PRIMARY KEY,
    store_id UUID NOT NULL REFERENCES stores(id),
    invoice_number VARCHAR(50) NOT NULL,
    idempotency_key VARCHAR(120) NOT NULL,
    customer_id UUID REFERENCES customers(id),
    cashier_id UUID NOT NULL REFERENCES users(id),
    status VARCHAR(25) NOT NULL,
    pricing_mode VARCHAR(20) NOT NULL,
    inter_state BOOLEAN NOT NULL DEFAULT FALSE,
    gross_amount NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    item_discount_amount NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    loyalty_discount_pct NUMERIC(5,2) NOT NULL DEFAULT 0.00,
    loyalty_discount_amount NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    manual_discount_pct NUMERIC(5,2) NOT NULL DEFAULT 0.00,
    manual_discount_amount NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    total_discount_amount NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    taxable_amount NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    cgst_amount NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    sgst_amount NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    igst_amount NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    total_tax_amount NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    net_payable_amount NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    paid_amount NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    notes TEXT,
    cancel_reason TEXT,
    cancelled_by UUID REFERENCES users(id),
    cancelled_at TIMESTAMP WITH TIME ZONE,
    sale_date TIMESTAMP WITH TIME ZONE NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_sales_store_invoice UNIQUE (store_id, invoice_number),
    CONSTRAINT uq_sales_store_idempotency UNIQUE (store_id, idempotency_key)
);

CREATE INDEX idx_sales_store_date ON sales(store_id, sale_date);
CREATE INDEX idx_sales_sale_date ON sales(sale_date);
CREATE INDEX idx_sales_customer_id ON sales(customer_id);
CREATE INDEX idx_sales_cashier_id ON sales(cashier_id);
CREATE INDEX idx_sales_status ON sales(status);

CREATE TABLE sale_items (
    id UUID PRIMARY KEY,
    sale_id UUID NOT NULL REFERENCES sales(id) ON DELETE CASCADE,
    variant_id UUID NOT NULL REFERENCES product_variants(id),
    product_name_snapshot VARCHAR(200) NOT NULL,
    sku_snapshot VARCHAR(100) NOT NULL,
    colour_snapshot VARCHAR(80),
    size_snapshot VARCHAR(50),
    hsn_snapshot VARCHAR(20),
    barcode_snapshot VARCHAR(64),
    quantity INTEGER NOT NULL,
    unit_price_snapshot NUMERIC(12,2) NOT NULL,
    gst_rate_snapshot NUMERIC(5,2) NOT NULL DEFAULT 0.00,
    item_discount_amount NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    taxable_amount NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    cgst_amount NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    sgst_amount NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    igst_amount NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    total_tax_amount NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    line_total NUMERIC(12,2) NOT NULL DEFAULT 0.00
);

CREATE INDEX idx_sale_items_sale_id ON sale_items(sale_id);
CREATE INDEX idx_sale_items_variant_id ON sale_items(variant_id);

CREATE TABLE discount_history (
    id UUID PRIMARY KEY,
    store_id UUID NOT NULL REFERENCES stores(id),
    sale_id UUID NOT NULL REFERENCES sales(id) ON DELETE CASCADE,
    customer_id UUID REFERENCES customers(id),
    loyalty_rule_id UUID REFERENCES loyalty_rules(id),
    original_discount_pct NUMERIC(5,2) NOT NULL DEFAULT 0.00,
    final_discount_pct NUMERIC(5,2) NOT NULL DEFAULT 0.00,
    discount_amount NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    is_manual_override BOOLEAN NOT NULL DEFAULT FALSE,
    override_reason TEXT,
    employee_id UUID REFERENCES users(id),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_discount_history_sale_id ON discount_history(sale_id);
CREATE INDEX idx_discount_history_store_date ON discount_history(store_id, created_at);

CREATE TABLE payments (
    id UUID PRIMARY KEY,
    store_id UUID NOT NULL REFERENCES stores(id),
    sale_id UUID NOT NULL REFERENCES sales(id) ON DELETE CASCADE,
    payment_method VARCHAR(25) NOT NULL,
    amount NUMERIC(12,2) NOT NULL,
    status VARCHAR(20) NOT NULL,
    transaction_reference VARCHAR(120),
    provider_name VARCHAR(80),
    provider_verified BOOLEAN NOT NULL DEFAULT FALSE,
    paid_at TIMESTAMP WITH TIME ZONE,
    notes TEXT,
    created_by UUID REFERENCES users(id),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_payments_sale_id ON payments(sale_id);
CREATE INDEX idx_payments_store_status ON payments(store_id, status);

CREATE TABLE invoices (
    id UUID PRIMARY KEY,
    store_id UUID NOT NULL REFERENCES stores(id),
    sale_id UUID NOT NULL UNIQUE REFERENCES sales(id) ON DELETE CASCADE,
    invoice_number VARCHAR(50) NOT NULL,
    snapshot_json TEXT NOT NULL,
    object_storage_path VARCHAR(500),
    reprint_count INTEGER NOT NULL DEFAULT 0,
    issued_at TIMESTAMP WITH TIME ZONE NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_invoices_store_number UNIQUE (store_id, invoice_number)
);

CREATE INDEX idx_invoices_sale_id ON invoices(sale_id);

-- ==========================================
-- 7. RETURNS & EXCHANGES
-- ==========================================

CREATE TABLE sales_returns (
    id UUID PRIMARY KEY,
    store_id UUID NOT NULL REFERENCES stores(id),
    original_sale_id UUID NOT NULL REFERENCES sales(id),
    return_number VARCHAR(50) NOT NULL,
    customer_id UUID REFERENCES customers(id),
    processed_by UUID NOT NULL REFERENCES users(id),
    total_refund_amount NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    refund_method VARCHAR(25) NOT NULL,
    refund_status VARCHAR(20) NOT NULL,
    reason TEXT NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_returns_store_number UNIQUE (store_id, return_number)
);

CREATE INDEX idx_returns_sale_id ON sales_returns(original_sale_id);
CREATE INDEX idx_returns_store_date ON sales_returns(store_id, created_at);

CREATE TABLE sales_return_items (
    id UUID PRIMARY KEY,
    return_id UUID NOT NULL REFERENCES sales_returns(id) ON DELETE CASCADE,
    sale_item_id UUID NOT NULL REFERENCES sale_items(id),
    variant_id UUID NOT NULL REFERENCES product_variants(id),
    quantity INTEGER NOT NULL,
    unit_refund_amount NUMERIC(12,2) NOT NULL,
    total_refund_amount NUMERIC(12,2) NOT NULL,
    stock_condition VARCHAR(20) NOT NULL,
    inspected BOOLEAN NOT NULL DEFAULT TRUE,
    notes TEXT
);

CREATE INDEX idx_return_items_return_id ON sales_return_items(return_id);

-- ==========================================
-- 8. REPORTING, SETTINGS & AUDIT LOGS
-- ==========================================

CREATE TABLE daily_sales_summary (
    id UUID PRIMARY KEY,
    store_id UUID NOT NULL REFERENCES stores(id),
    summary_date DATE NOT NULL,
    total_invoices INTEGER NOT NULL DEFAULT 0,
    gross_sales NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    total_discounts NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    total_tax NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    net_sales NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    cash_total NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    upi_total NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    card_total NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    other_total NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    products_sold INTEGER NOT NULL DEFAULT 0,
    total_refunds NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_daily_summary_store_date UNIQUE (store_id, summary_date)
);

CREATE TABLE expenses (
    id UUID PRIMARY KEY,
    store_id UUID NOT NULL REFERENCES stores(id),
    category VARCHAR(100) NOT NULL,
    description TEXT,
    amount NUMERIC(12,2) NOT NULL,
    expense_date DATE NOT NULL,
    recorded_by UUID REFERENCES users(id),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_expenses_store_date ON expenses(store_id, expense_date);

CREATE TABLE tax_configurations (
    id UUID PRIMARY KEY,
    store_id UUID NOT NULL REFERENCES stores(id),
    name VARCHAR(100) NOT NULL,
    hsn_code VARCHAR(20),
    gst_rate NUMERIC(5,2) NOT NULL,
    tax_exempt BOOLEAN NOT NULL DEFAULT FALSE,
    effective_from DATE NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_tax_config_store ON tax_configurations(store_id, active);

CREATE TABLE store_settings (
    id UUID PRIMARY KEY,
    store_id UUID NOT NULL UNIQUE REFERENCES stores(id),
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
    invoice_prefix VARCHAR(20) NOT NULL DEFAULT 'INV',
    next_invoice_seq BIGINT NOT NULL DEFAULT 1,
    return_policy TEXT,
    terms_and_conditions TEXT,
    receipt_footer_message TEXT,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE audit_logs (
    id UUID PRIMARY KEY,
    store_id UUID REFERENCES stores(id),
    user_id UUID,
    username VARCHAR(100),
    action VARCHAR(80) NOT NULL,
    entity_type VARCHAR(80) NOT NULL,
    entity_id VARCHAR(100),
    old_values TEXT,
    new_values TEXT,
    ip_address VARCHAR(64),
    success BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_audit_logs_store_created ON audit_logs(store_id, created_at);
CREATE INDEX idx_audit_logs_action ON audit_logs(action);
CREATE INDEX idx_audit_logs_user ON audit_logs(user_id);
