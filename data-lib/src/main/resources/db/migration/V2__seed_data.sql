-- Seed Customers (Kenyan Context, KES Limits)
INSERT INTO customers (id, full_name, email, phone_number, segment, credit_score, consolidated_billing_day, preferred_channel)
VALUES
    ('11111111-1111-1111-1111-111111111111', 'Wanjiku Kamau', 'wanjiku.kamau@example.co.ke', '+254712345678', 'VIP', 780, 5, 'SMS'),
    ('22222222-2222-2222-2222-222222222222', 'Otieno Odhiambo', 'otieno.odhiambo@example.co.ke', '+254723456789', 'STANDARD', 650, NULL, 'EMAIL'),
    ('33333333-3333-3333-3333-333333333333', 'Amina Hassan', 'amina.hassan@example.co.ke', '+254734567890', 'SME', 720, 15, 'SMS');

INSERT INTO customer_loan_limits (customer_id, currency, max_limit, utilized_limit, risk_grade)
VALUES
    ('11111111-1111-1111-1111-111111111111', 'KES', 250000.0000, 0.0000, 'A'),
    ('22222222-2222-2222-2222-222222222222', 'KES', 50000.0000, 0.0000, 'B'),
    ('33333333-3333-3333-3333-333333333333', 'KES', 500000.0000, 0.0000, 'A');

-- Seed Loan Products (1 Lump-Sum Short-Term Loan & 1 Multi-Installment SME Loan)
INSERT INTO products (id, code, name, description, currency, min_amount, max_amount, tenure_value, tenure_unit, default_structure, installment_count, grace_period_days, write_off_days)
VALUES
    ('aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa', 'MOBILE_30D', '30-Day Quick Mobile Loan', 'Single lump-sum 30-day emergency loan in KES', 'KES', 1000.0000, 100000.0000, 30, 'DAYS', 'LUMP_SUM', 1, 2, 60),
    ('bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb', 'BIASHARA_3M', '3-Month Biashara Installment Loan', '3 monthly installments for working capital', 'KES', 10000.0000, 500000.0000, 3, 'MONTHS', 'INSTALLMENTS', 3, 3, 90);

-- Seed Product Fee Rules
INSERT INTO product_fees (product_id, fee_type, calculation_type, amount, application_timing, days_after_due)
VALUES
    -- Fees for 30-Day Quick Mobile Loan
    ('aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa', 'SERVICE_FEE', 'PERCENTAGE', 5.0000, 'ORIGINATION', 0),
    ('aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa', 'DAILY_FEE', 'PERCENTAGE', 0.1500, 'DAILY_ACCRUAL', 1),
    ('aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa', 'LATE_FEE', 'FIXED', 500.0000, 'OVERDUE', 3),

    -- Fees for 3-Month Biashara Installment Loan
    ('bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb', 'SERVICE_FEE', 'FIXED', 1500.0000, 'ORIGINATION', 0),
    ('bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb', 'LATE_FEE', 'PERCENTAGE', 2.5000, 'OVERDUE', 5);

-- Seed Notification Templates
INSERT INTO notification_templates (event_type, channel, customer_segment, subject, body_template)
VALUES
    ('LOAN_CREATED', 'SMS', 'ALL', NULL, 'Jambo {{customerName}}, your loan {{loanReference}} of KES {{amount}} has been disbursed. First due date: {{dueDate}}.'),
    ('LOAN_CREATED', 'EMAIL', 'ALL', 'Loan Disbursed: {{loanReference}}', 'Dear {{customerName}}, your loan ({{loanReference}}) for KES {{amount}} is now active. Due date: {{dueDate}}.'),
    ('LOAN_OVERDUE', 'SMS', 'ALL', NULL, 'ALERT {{customerName}}: Loan {{loanReference}} is overdue. Outstanding balance: KES {{outstandingBalance}}. Please repay to avoid extra fees.'),
    ('LOAN_OVERDUE', 'EMAIL', 'ALL', 'Overdue Notice: {{loanReference}}', 'Dear {{customerName}}, your loan {{loanReference}} is past due. Current balance: KES {{outstandingBalance}}.'),
    ('REPAYMENT_RECEIVED', 'SMS', 'ALL', NULL, 'Asante {{customerName}}! We received KES {{paidAmount}} for loan {{loanReference}}. Remaining balance: KES {{outstandingBalance}}.');
