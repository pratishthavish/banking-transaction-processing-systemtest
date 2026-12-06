
-- 1. Top 10 accounts by transaction volume
WITH account_transactions AS (
    SELECT source_account_no AS account_no
    FROM bank_transaction
    WHERE source_account_no IS NOT NULL
    UNION ALL
    SELECT destination_account_no
    FROM bank_transaction
    WHERE destination_account_no IS NOT NULL
)
SELECT a.account_no, c.name AS customer_name, COUNT(*) AS transaction_count
FROM account_transactions t
         JOIN account a ON a.account_no = t.account_no
         JOIN customer c ON c.customer_id = a.customer_id
GROUP BY a.account_no, c.name
ORDER BY transaction_count DESC
    LIMIT 10;

-- 2. Failed and rejected transactions grouped by reason
SELECT outcome, reason, COUNT(*) AS transaction_count
FROM transaction_audit
WHERE outcome IN ('FAILED', 'REJECTED')
GROUP BY outcome, reason
ORDER BY transaction_count DESC;

-- 3. Daily successful transaction amount by type
SELECT DATE(created_at) AS transaction_date,
    transaction_type,
    COUNT(*) AS transaction_count,
    SUM(amount) AS total_amount
FROM bank_transaction
WHERE status = 'SUCCESS'
GROUP BY DATE(created_at), transaction_type
ORDER BY transaction_date, transaction_type;

-- 4. Accounts with more than N transactions
WITH account_transactions AS (
    SELECT source_account_no AS account_no
    FROM bank_transaction
    WHERE source_account_no IS NOT NULL
    UNION ALL
    SELECT destination_account_no
    FROM bank_transaction
    WHERE destination_account_no IS NOT NULL
),
     account_counts AS (
         SELECT account_no, COUNT(*) AS transaction_count
         FROM account_transactions
         GROUP BY account_no
     )
SELECT a.account_no, c.name AS customer_name, ac.transaction_count
FROM account_counts ac
         JOIN account a ON a.account_no = ac.account_no
         JOIN customer c ON c.customer_id = a.customer_id
WHERE ac.transaction_count > 5
ORDER BY ac.transaction_count DESC;

-- 5. Complete transaction history for a customer
SELECT c.customer_id, c.name AS customer_name,
       a.account_no, bt.transaction_id, bt.transaction_type,
       bt.source_account_no, bt.destination_account_no,
       bt.amount, bt.status, bt.description, bt.created_at
FROM customer c
         JOIN account a ON a.customer_id = c.customer_id
         JOIN bank_transaction bt
              ON bt.source_account_no = a.account_no
                  OR bt.destination_account_no = a.account_no
WHERE c.customer_id = '90000000-0000-0000-0000-000000000001'
ORDER BY bt.created_at DESC;
