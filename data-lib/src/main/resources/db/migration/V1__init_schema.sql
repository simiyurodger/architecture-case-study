CREATE EXTENSION IF NOT EXISTS "pgcrypto";

-- ============================================================================
-- 1. CUSTOMER DOMAIN (Owned by customer-service)
-- ============================================================================
CREATE TABLE customers (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    full_name VARCHAR(150) NOT NULL,
    email VARCHAR(150) NOT NULL UNIQUE,
    phone_number VARCHAR(30) NOT NULL UNIQUE,
    segment VARCHAR(50) NOT NULL DEFAULT 'STANDARD', -- STANDARD, VIP, SME
    credit_score INT NOT NULL DEFAULT 600,
    consolidated_billing_day INT CHECK (consolidated_billing_day BETWEEN 1 AND 28),
    preferred_channel VARCHAR(20) NOT NULL DEFAULT 'SMS', -- SMS, EMAIL, PUSH
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE customer_loan_limits (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    customer_id UUID NOT NULL UNIQUE REFERENCES customers(id) ON DELETE CASCADE,
    currency VARCHAR(3) NOT NULL DEFAULT 'KES',
    max_limit NUMERIC(19, 4) NOT NULL CHECK (max_limit >= 0),
    utilized_limit NUMERIC(19, 4) NOT NULL DEFAULT 0 CHECK (utilized_limit >= 0),
    risk_grade VARCHAR(10) NOT NULL DEFAULT 'B',
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_limit_bounds CHECK (utilized_limit <= max_limit)
);

-- ============================================================================
-- 2. PRODUCT DOMAIN (Owned by product-service)
-- ============================================================================
CREATE TABLE products (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code VARCHAR(50) NOT NULL UNIQUE,
    name VARCHAR(150) NOT NULL,
    description TEXT,
    currency VARCHAR(3) NOT NULL DEFAULT 'KES',
    min_amount NUMERIC(19, 4) NOT NULL CHECK (min_amount > 0),
    max_amount NUMERIC(19, 4) NOT NULL CHECK (max_amount >= min_amount),
    tenure_value INT NOT NULL CHECK (tenure_value > 0),
    tenure_unit VARCHAR(20) NOT NULL, -- DAYS, MONTHS
    default_structure VARCHAR(20) NOT NULL, -- LUMP_SUM, INSTALLMENTS
    installment_count INT NOT NULL DEFAULT 1 CHECK (installment_count >= 1),
    grace_period_days INT NOT NULL DEFAULT 0 CHECK (grace_period_days >= 0),
    write_off_days INT NOT NULL DEFAULT 90 CHECK (write_off_days > 0),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE product_fees (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    product_id UUID NOT NULL REFERENCES products(id) ON DELETE CASCADE,
    fee_type VARCHAR(30) NOT NULL, -- SERVICE_FEE, DAILY_FEE, LATE_FEE
    calculation_type VARCHAR(20) NOT NULL, -- FIXED, PERCENTAGE
    amount NUMERIC(19, 4) NOT NULL CHECK (amount >= 0),
    application_timing VARCHAR(30) NOT NULL, -- ORIGINATION, POST_DISBURSEMENT, DAILY_ACCRUAL, OVERDUE
    days_after_due INT NOT NULL DEFAULT 0 CHECK (days_after_due >= 0),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- ============================================================================
-- 3. LOAN DOMAIN (Owned by loan-service)
-- ============================================================================
CREATE TABLE loans (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    loan_reference VARCHAR(50) NOT NULL UNIQUE,
    customer_id UUID NOT NULL REFERENCES customers(id),
    product_id UUID NOT NULL REFERENCES products(id),
    currency VARCHAR(3) NOT NULL DEFAULT 'KES',
    principal_amount NUMERIC(19, 4) NOT NULL CHECK (principal_amount > 0),
    total_fee_amount NUMERIC(19, 4) NOT NULL DEFAULT 0,
    total_repaid_amount NUMERIC(19, 4) NOT NULL DEFAULT 0,
    outstanding_balance NUMERIC(19, 4) NOT NULL,
    structure VARCHAR(20) NOT NULL, -- LUMP_SUM, INSTALLMENTS
    consolidated_billing BOOLEAN NOT NULL DEFAULT FALSE,
    status VARCHAR(20) NOT NULL, -- OPEN, CLOSED, CANCELLED, OVERDUE, WRITTEN_OFF
    disbursed_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    closed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE installments (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    loan_id UUID NOT NULL REFERENCES loans(id) ON DELETE CASCADE,
    installment_number INT NOT NULL,
    due_date DATE NOT NULL,
    principal_due NUMERIC(19, 4) NOT NULL,
    fee_due NUMERIC(19, 4) NOT NULL DEFAULT 0,
    paid_amount NUMERIC(19, 4) NOT NULL DEFAULT 0,
    status VARCHAR(20) NOT NULL, -- PENDING, PARTIAL, PAID, OVERDUE
    last_fee_accrual_date DATE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (loan_id, installment_number)
);

CREATE TABLE fee_ledger (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    loan_id UUID NOT NULL REFERENCES loans(id) ON DELETE CASCADE,
    installment_id UUID REFERENCES installments(id) ON DELETE SET NULL,
    fee_type VARCHAR(30) NOT NULL,
    amount NUMERIC(19, 4) NOT NULL,
    applied_date DATE NOT NULL,
    idempotency_key VARCHAR(100) NOT NULL UNIQUE,
    notes VARCHAR(255),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE repayments (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    loan_id UUID NOT NULL REFERENCES loans(id) ON DELETE CASCADE,
    payment_reference VARCHAR(100) NOT NULL UNIQUE,
    currency VARCHAR(3) NOT NULL DEFAULT 'KES',
    amount NUMERIC(19, 4) NOT NULL CHECK (amount > 0),
    allocated_to_fees NUMERIC(19, 4) NOT NULL DEFAULT 0,
    allocated_to_principal NUMERIC(19, 4) NOT NULL DEFAULT 0,
    paid_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Transactional Outbox Table for Reliable Event Publishing
CREATE TABLE outbox_events (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    aggregate_type VARCHAR(50) NOT NULL, -- LOAN, REPAYMENT
    aggregate_id UUID NOT NULL,
    event_type VARCHAR(100) NOT NULL, -- LOAN_CREATED, LOAN_OVERDUE, REPAYMENT_RECEIVED, LOAN_CLOSED
    payload JSONB NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING', -- PENDING, PROCESSED, FAILED
    retry_count INT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    processed_at TIMESTAMPTZ
);

CREATE INDEX idx_installments_due_status ON installments(due_date, status);
CREATE INDEX idx_outbox_status_created ON outbox_events(status, created_at);

-- ============================================================================
-- 4. NOTIFICATION DOMAIN (Owned by notification-service)
-- ============================================================================
CREATE TABLE notification_templates (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    event_type VARCHAR(100) NOT NULL,
    channel VARCHAR(20) NOT NULL, -- SMS, EMAIL, PUSH
    customer_segment VARCHAR(50) NOT NULL DEFAULT 'ALL',
    subject VARCHAR(200),
    body_template TEXT NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (event_type, channel, customer_segment)
);

CREATE TABLE notification_logs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    outbox_event_id UUID NOT NULL UNIQUE, -- Ensures idempotent event consumption
    customer_id UUID NOT NULL REFERENCES customers(id),
    loan_id UUID REFERENCES loans(id),
    channel VARCHAR(20) NOT NULL,
    recipient VARCHAR(150) NOT NULL,
    rendered_content TEXT NOT NULL,
    status VARCHAR(20) NOT NULL, -- SENT, FAILED, SKIPPED
    sent_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
