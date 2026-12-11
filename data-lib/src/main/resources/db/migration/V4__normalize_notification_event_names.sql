UPDATE notification_templates
SET event_type = 'loan.disbursed'
WHERE event_type = 'LOAN_CREATED';

UPDATE notification_templates
SET event_type = 'loan.installment.overdue'
WHERE event_type = 'LOAN_OVERDUE';

UPDATE notification_templates
SET event_type = 'loan.repaid'
WHERE event_type = 'REPAYMENT_RECEIVED';
