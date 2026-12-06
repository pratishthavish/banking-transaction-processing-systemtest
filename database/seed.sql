
BEGIN;

INSERT INTO customer (customer_id, name, email) VALUES
                                                    ('90000000-0000-0000-0000-000000000001', 'Aarav Sharma', 'aarav.seed@example.com'),
                                                    ('90000000-0000-0000-0000-000000000002', 'Diya Verma', 'diya.seed@example.com'),
                                                    ('90000000-0000-0000-0000-000000000003', 'Kabir Singh', 'kabir.seed@example.com')
    ON CONFLICT (customer_id) DO NOTHING;

INSERT INTO account (account_no, customer_id, balance, account_type, status) VALUES
                                                                                 ('AC900001', '90000000-0000-0000-0000-000000000001', 12500.00, 'SAVINGS', 'ACTIVE'),
                                                                                 ('AC900002', '90000000-0000-0000-0000-000000000002', 5300.00, 'CURRENT', 'ACTIVE'),
                                                                                 ('AC900003', '90000000-0000-0000-0000-000000000003', 3500.00, 'SAVINGS', 'ACTIVE')
    ON CONFLICT (account_no) DO NOTHING;

INSERT INTO bank_transaction (
    transaction_id, idempotency_key, transaction_type,
    source_account_no, destination_account_no, amount,
    status, description, created_at
) VALUES
      ('SEED-TX-001', 'SEED-IDEM-001', 'DEPOSIT', NULL, 'AC900001', 5000.00, 'SUCCESS', 'Initial deposit', '2026-11-25 09:00:00'),
      ('SEED-TX-002', 'SEED-IDEM-002', 'WITHDRAW', 'AC900001', NULL, 1000.00, 'SUCCESS', 'Cash withdrawal', '2026-11-25 10:00:00'),
      ('SEED-TX-003', 'SEED-IDEM-003', 'TRANSFER', 'AC900001', 'AC900002', 1500.00, 'SUCCESS', 'Transfer to another account', '2026-11-26 11:00:00'),
      ('SEED-TX-004', 'SEED-IDEM-004', 'DEPOSIT', NULL, 'AC900002', 3000.00, 'SUCCESS', 'Salary deposit', '2026-11-27 09:30:00'),
      ('SEED-TX-005', 'SEED-IDEM-005', 'WITHDRAW', 'AC900002', NULL, 500.00, 'SUCCESS', 'ATM withdrawal', '2026-11-27 12:00:00'),
      ('SEED-TX-006', 'SEED-IDEM-006', 'DEPOSIT', NULL, 'AC900003', 2500.00, 'SUCCESS', 'Savings deposit', '2026-11-28 10:00:00'),
      ('SEED-TX-007', 'SEED-IDEM-007', 'TRANSFER', 'AC900002', 'AC900003', 700.00, 'SUCCESS', 'Personal transfer', '2026-11-29 14:00:00'),
      ('SEED-TX-008', 'SEED-IDEM-008', 'WITHDRAW', 'AC900003', NULL, 200.00, 'SUCCESS', 'Cash withdrawal', '2026-11-30 15:00:00'),
      ('SEED-TX-009', 'SEED-IDEM-009', 'WITHDRAW', 'AC900001', NULL, 999999.00, 'REJECTED', 'Insufficient funds test', '2026-12-01 10:00:00'),
      ('SEED-TX-010', 'SEED-IDEM-010', 'TRANSFER', 'AC900002', 'AC900003', 999999.00, 'REJECTED', 'Insufficient funds transfer test', '2026-12-02 11:00:00'),
      ('SEED-TX-011', 'SEED-IDEM-011', 'DEPOSIT', NULL, 'AC900003', 1000.00, 'FAILED', 'Simulated processing failure', '2026-12-03 12:00:00')
    ON CONFLICT (transaction_id) DO NOTHING;

INSERT INTO transaction_audit (transaction_id, outcome, reason, created_at) VALUES
                                                                                ('SEED-TX-001', 'SUCCESS', NULL, '2026-11-25 09:00:00'),
                                                                                ('SEED-TX-002', 'SUCCESS', NULL, '2026-11-25 10:00:00'),
                                                                                ('SEED-TX-003', 'SUCCESS', NULL, '2026-11-26 11:00:00'),
                                                                                ('SEED-TX-004', 'SUCCESS', NULL, '2026-11-27 09:30:00'),
                                                                                ('SEED-TX-005', 'SUCCESS', NULL, '2026-11-27 12:00:00'),
                                                                                ('SEED-TX-006', 'SUCCESS', NULL, '2026-11-28 10:00:00'),
                                                                                ('SEED-TX-007', 'SUCCESS', NULL, '2026-11-29 14:00:00'),
                                                                                ('SEED-TX-008', 'SUCCESS', NULL, '2026-11-30 15:00:00'),
                                                                                ('SEED-TX-009', 'REJECTED', 'Insufficient funds', '2026-12-01 10:00:00'),
                                                                                ('SEED-TX-010', 'REJECTED', 'Insufficient funds for transfer', '2026-12-02 11:00:00'),
                                                                                ('SEED-TX-011', 'FAILED', 'Simulated processing failure', '2026-12-03 12:00:00')
    ON CONFLICT DO NOTHING;

INSERT INTO failed_transaction (transaction_id, failure_reason, created_at) VALUES
    ('SEED-TX-011', 'Simulated processing failure', '2026-12-03 12:00:00')
    ON CONFLICT (transaction_id) DO NOTHING;
INSERT INTO customer (customer_id, name, email)
SELECT
    '90000000-0000-0000-0000-' || LPAD(i::TEXT, 12, '0'),
    'Seed Customer ' || i,
    'seed.customer.' || i || '@example.com'
FROM generate_series(4, 50) AS i
    ON CONFLICT (customer_id) DO NOTHING;

INSERT INTO account (account_no, customer_id, balance, account_type, status)
SELECT
    'AC9' || LPAD(i::TEXT, 5, '0'),
    '90000000-0000-0000-0000-' || LPAD(i::TEXT, 12, '0'),
    1000.00,
    CASE WHEN i % 2 = 0 THEN 'SAVINGS' ELSE 'CURRENT' END,
    'ACTIVE'
FROM generate_series(4, 50) AS i
    ON CONFLICT (account_no) DO NOTHING;

INSERT INTO bank_transaction (
    transaction_id, idempotency_key, transaction_type,
    source_account_no, destination_account_no, amount,
    status, description, created_at
)
SELECT
    'SEED-TX-' || LPAD((i + 8)::TEXT, 3, '0'),
    'SEED-IDEM-' || LPAD((i + 8)::TEXT, 3, '0'),
    'DEPOSIT',
    NULL,
    'AC9' || LPAD(i::TEXT, 5, '0'),
    1000.00,
    'SUCCESS',
    'Initial seed deposit',
    TIMESTAMP '2026-12-04 09:00:00' + (i - 4) * INTERVAL '1 minute'
FROM generate_series(4, 50) AS i
ON CONFLICT (transaction_id) DO NOTHING;

INSERT INTO transaction_audit (transaction_id, outcome, reason, created_at)
SELECT
    'SEED-TX-' || LPAD((i + 8)::TEXT, 3, '0'),
    'SUCCESS',
    NULL,
    TIMESTAMP '2026-12-04 09:00:00' + (i - 4) * INTERVAL '1 minute'
FROM generate_series(4, 50) AS i
ON CONFLICT DO NOTHING;
COMMIT;
