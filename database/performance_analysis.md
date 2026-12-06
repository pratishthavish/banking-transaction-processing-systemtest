
# SQL Performance Analysis

Performance testing was conducted using PostgreSQL EXPLAIN ANALYZE with BUFFERS on the banking_schema_test database.

## 1. Top 10 Accounts by Transaction Volume

- Execution Time: 0.606 ms
- Planning Time: 17.406 ms
- Rows Returned: 10
- Shared Buffer Hits: 10
- Operations: Sequential Scan, Hash Join, HashAggregate, Top-N Heapsort

PostgreSQL used sequential scans because the test tables contain relatively few records. Hash joins combined account and customer information, while hash aggregation calculated transaction counts.

## 2. Failed Transactions Grouped by Reason

- Execution Time: 0.138 ms
- Planning Time: 4.348 ms
- Rows Returned: 3
- Shared Buffer Hits: 1
- Operations: Sequential Scan, HashAggregate, Quicksort

PostgreSQL scanned transaction_audit, filtered FAILED and REJECTED records, grouped them by outcome and reason, and sorted the results by transaction count.

## 3. Daily Transaction Amount by Type

- Execution Time: 0.387 ms
- Planning Time: 0.527 ms
- Rows Returned: 9
- Shared Buffer Hits: 4
- Operations: Sequential Scan, Sort, GroupAggregate

PostgreSQL scanned bank_transaction, filtered successful transactions, sorted them by transaction date and type, and calculated daily transaction counts and amounts.

## Observations

- All three queries executed successfully.
- Execution times were below 1 ms in this test run.
- Sequential scans were selected because the test dataset is small.
- Indexes may become more beneficial as transaction volume increases.
- Query execution time depends on database size, cache state, hardware, and system load.
- These results represent a small test dataset and should not be treated as production-scale benchmarks.
