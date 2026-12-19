# SQL Performance Analysis

Performance testing was conducted using PostgreSQL EXPLAIN ANALYZE with BUFFERS on the `banking_schema_test` database.

## 1. Top 10 Accounts by Transaction Volume

- **Execution Time:** 0.606 ms
- **Planning Time:** 17.406 ms
- **Rows Returned:** 10
- **Shared Buffer Hits:** 10
- **Operations:** Sequential Scan, Hash Join, HashAggregate, Top-N Heapsort

PostgreSQL used sequential scans because the test tables contain relatively few records. Hash joins combined account and customer information, while hash aggregation calculated transaction counts.

## 2. Failed Transactions Grouped by Reason

- **Execution Time:** 0.138 ms
- **Planning Time:** 4.348 ms
- **Rows Returned:** 3
- **Shared Buffer Hits:** 1
- **Operations:** Sequential Scan, HashAggregate, Quicksort

PostgreSQL scanned `transaction_audit`, filtered FAILED and REJECTED records, grouped them by outcome and reason, and sorted the results by transaction count.

## 3. Daily Transaction Amount by Type

- **Execution Time:** 0.387 ms
- **Planning Time:** 0.527 ms
- **Rows Returned:** 9
- **Shared Buffer Hits:** 4
- **Operations:** Sequential Scan, Sort, GroupAggregate

PostgreSQL scanned `bank_transaction`, filtered successful transactions, sorted them by transaction date and type, and calculated daily transaction counts and amounts.

## SQL Performance Observations

- All three queries executed successfully.
- Execution times were below 1 ms in this test run.
- Sequential scans were selected because the test dataset is small.
- Indexes may become more beneficial as transaction volume increases.
- Query execution time depends on database size, cache state, hardware, and system load.
- These results represent a small test dataset and should not be treated as production-scale benchmarks.

## Java Transaction Performance Benchmark

The banking transaction processing system was benchmarked using Java, PostgreSQL, JDBC, and HikariCP connection pooling.

### Test Configuration

- Total transactions per configuration: 50,000
- Worker thread configurations: 1, 5, 10, and 20
- Transaction type: Deposit
- Transaction amount: INR 1.00
- Database: PostgreSQL (`banking_test_db`)
- Connection pool: HikariCP
- Money representation: Java `BigDecimal`

### Final Benchmark Results

| Worker Threads | Completed Transactions | Execution Time | Average Latency | Throughput |
|---:|---:|---:|---:|---:|
| 1 | 50,000 | 102.08 sec | 2.034 ms | 489.83 tx/sec |
| 5 | 50,000 | 22.59 sec | 2.207 ms | 2,213.46 tx/sec |
| 10 | 50,000 | 17.31 sec | 3.363 ms | 2,889.07 tx/sec |
| 20 | 50,000 | 23.40 sec | 8.873 ms | 2,136.79 tx/sec |

### Benchmark Observations

- All four configurations completed 50,000 transactions successfully.
- The highest throughput was achieved with 10 worker threads at 2,889.07 transactions per second.
- Increasing workers from 1 to 10 significantly improved throughput.
- Throughput decreased at 20 workers, indicating additional concurrency and database contention overhead.
- Average latency increased as worker count increased because concurrent transactions compete for database and connection-pool resources.
- The final account balance was INR 50,000.00 for every configuration, confirming transaction balance integrity.

### Conclusion

The final benchmark indicates that increasing concurrency improves transaction throughput up to an optimal point. In this test environment, 10 worker threads provided the best throughput. Increasing concurrency beyond this point did not improve performance.

These results are specific to the test environment and workload. Production performance may vary depending on database configuration, hardware, connection-pool settings, and transaction workload.