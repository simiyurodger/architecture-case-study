INSERT INTO notification_templates
    (event_type, channel, customer_segment, subject, body_template)
VALUES
    ('loan.due.reminder', 'SMS', 'ALL', NULL,
     'Reminder {{customerName}}: installment {{installmentNumber}} for loan {{loanReference}} of KES {{amountDue}} is due on {{dueDate}}.'),
    ('loan.due.reminder', 'EMAIL', 'ALL',
     'Payment reminder: {{loanReference}}',
     'Dear {{customerName}}, installment {{installmentNumber}} for loan {{loanReference}} of KES {{amountDue}} is due on {{dueDate}}.');
