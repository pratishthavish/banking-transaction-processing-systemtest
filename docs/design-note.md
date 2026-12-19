# Design Note

## Multi-Threaded Banking Transaction Processing System

### 1. Overview

The system is designed to process banking transactions reliably under concurrent execution. It uses Java 21, JDBC, PostgreSQL, HikariCP and a bounded thread pool.

The primary design goals are:
- Maintain accurate account balances.
- Prevent duplicate transaction processing.
- Ensure database consistency.
- Handle concurrent requests safely.
- Maintain an auditable transaction history.

### 2. Database Transaction Boundaries

Deposit, withdrawal and transfer operations are executed within explicit JDBC database transactions.

The transaction processing flow is:

1. Obtain a database connection.
2. Disable auto-commit.
3. Validate the transaction request.
4. Lock the required account records.
5. Verify account status and available balance.
6. Update account balances.
7. Insert the transaction record.
8. Insert the corresponding audit record.
9. Commit the database transaction.

If an unexpected database error occurs, the transaction is rolled back to prevent partial financial updates.

This ensures atomicity: either all required database changes succeed, or none of them are committed.

### 3. Concurrency and Locking Strategy

The system uses pessimistic database locking through PostgreSQL `SELECT FOR UPDATE`.

When a transaction accesses an account, its row is locked until the database transaction completes.

Benefits:
- Prevents simultaneous transactions from incorrectly modifying the same balance.
- Prevents lost updates.
- Ensures withdrawals cannot successfully produce negative balances.
- Protects account balance consistency during concurrent execution.

For transfers involving two accounts, account locks are acquired in deterministic account-number order.

This reduces the possibility of deadlocks caused by transactions acquiring the same account locks in opposite orders.

The database also enforces a CHECK constraint requiring account balances to be greater than or equal to zero.

### 4. Idempotency Strategy

The system uses an idempotency key to identify repeated transaction requests.

Idempotency is enforced at two levels:

**Application level**
- The application checks whether the idempotency key has already been processed.
- If the same key and request are received again, the existing transaction result is returned.
- If the same key is reused with different transaction details, the request is rejected.

**Database level**
- The `bank_transaction` table has a UNIQUE constraint on `idempotency_key`.
- A PostgreSQL transaction-level advisory lock serializes requests using the same key.

This prevents duplicate requests from applying the same financial operation more than once.

Automated tests verify duplicate transaction handling.

### 5. Database Index Choices

The following indexes support common banking operations and reporting queries.

| Index | Purpose |
|---|---|
| `idx_account_customer` | Retrieves accounts belonging to a customer. |
| `idx_transaction_source` | Searches transactions by source account. |
| `idx_transaction_destination` | Searches transactions by destination account. |
| `idx_transaction_created` | Supports date-based transaction queries and reports. |
| `idx_transaction_status` | Filters transactions by SUCCESS, FAILED or REJECTED status. |
| `idx_audit_transaction` | Retrieves audit records for a transaction. |

Primary keys and UNIQUE constraints also create supporting indexes in PostgreSQL.

Indexes improve read performance, although they introduce additional storage and write-maintenance overhead.

### 6. Failure Handling and Auditability

Transactions are recorded with one of the following statuses:

- `SUCCESS`: The transaction completed successfully.
- `FAILED`: An unexpected processing or database failure occurred.
- `REJECTED`: The request failed a business validation rule.

The `transaction_audit` table stores transaction outcomes and reasons. The `failed_transaction` table stores additional details for failed transactions.

When a transaction fails unexpectedly, the application rolls back the database transaction to prevent partial balance updates.

SLF4J and Logback provide structured application logging. Log entries include:
- Timestamp and log level.
- Transaction ID and request ID where applicable.
- Processing thread and account identifier.
- Transaction operation and result.
- Processing duration.
- Error category and failure reason.

Logs are written to `logs/banking.log`, with rolling-file configuration for log retention. Sensitive credentials and passwords are not included in transaction logs.

### 7. Performance and Scalability

The application uses a bounded thread pool to process multiple requests concurrently.

HikariCP manages reusable PostgreSQL connections.

Performance testing was conducted with 50,000 simulated transactions using 1, 5, 10 and 20 worker threads.

The benchmark demonstrated that throughput improved as concurrency increased up to 10 workers. At 20 workers, throughput decreased because of increased contention and database resource competition.

The results demonstrate that increasing the number of threads does not always increase transaction throughput.

### 8. Conclusion

The system combines database transactions, pessimistic row-level locking, idempotency, database constraints, auditing and concurrent processing to provide reliable banking transaction handling.

The design prioritizes financial data integrity, consistency, traceability and predictable behavior under concurrent workloads.