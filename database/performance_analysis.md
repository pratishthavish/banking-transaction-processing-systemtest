# SQL and Transaction Performance Analysis

## 1. Overview

This document presents the SQL query performance analysis and Java transaction benchmark results for the Banking Transaction Processing System.

The analysis covers:

- SQL query execution plans using PostgreSQL `EXPLAIN ANALYZE`.
- Query execution time and planning time.
- Database scan and aggregation operations.
- Java transaction throughput under different worker thread configurations.
- Transaction success and failure counts.
- Average transaction latency and final account balance.

---

## 2. Database Performance Analysis

### Database Configuration

- Database: PostgreSQL
- Database used for analysis: `banking_schema_test`
- Query analysis tool: `EXPLAIN ANALYZE`
- Query type: Reporting and aggregation queries

### Query 1: Top 10 Accounts by Balance

**Purpose:** Retrieve the ten accounts with the highest balances.

**Execution Results:**

| Metric | Result |
|---|---:|
| Execution Time | 0.606 ms |
| Planning Time | 17.406 ms |
| Rows Returned | 10 |
| Shared Buffer Hits | 10 |

**Execution Plan Observations:**

- Sequential scan was used for the small dataset.
- Hash join combined the relevant account and customer information.
- Hash aggregate processed grouped records.
- Top-N heapsort selected the highest balances.

**Analysis:**

The query completed successfully and returned the expected ten accounts. PostgreSQL selected a sequential scan because the test dataset was relatively small.

### Query 2: Failed Transactions Grouped by Reason

**Purpose:** Retrieve failed and rejected transaction counts grouped by failure reason.

**Execution Results:**

| Metric | Result |
|---|---:|
| Execution Time | 0.138 ms |
| Planning Time | 4.348 ms |
| Rows Returned | 3 |
| Shared Buffer Hits | 1 |

**Execution Plan Observations:**

- Sequential scan retrieved the relevant transaction records.
- Hash aggregate grouped transactions by failure reason.
- Quicksort was used for sorting the grouped results.

**Analysis:**

The query completed successfully and returned three grouped results. Its execution time was below one millisecond for the available dataset.

### Query 3: Daily Transaction Amount by Type

**Purpose:** Calculate daily transaction amounts grouped by transaction type.

**Execution Results:**

| Metric | Result |
|---|---:|
| Execution Time | 0.387 ms |
| Planning Time | 0.527 ms |
| Rows Returned | 9 |
| Shared Buffer Hits | 4 |

**Execution Plan Observations:**

- Sequential scan retrieved transaction records.
- Sorting arranged records for aggregation.
- Group aggregate calculated daily transaction totals by type.

**Analysis:**

The query completed successfully and returned nine grouped results. The execution time remained below one millisecond for the test dataset.

---

## 3. SQL Performance Observations

- All three analyzed queries executed successfully.
- Query execution times were below one millisecond in the recorded test runs.
- PostgreSQL used sequential scans because the test dataset was relatively small.
- Aggregation and sorting operations were handled by PostgreSQL.
- Indexes become more beneficial as the volume of transaction records increases.
- Query planning and execution times can vary depending on database statistics, system resources, and dataset size.

### Index Optimization

The failed and rejected transaction report was optimized using a partial index.

The recorded execution time improved from 199.102 ms to 0.312 ms.

This represents an improvement of approximately 638 times for the measured query.

The optimization demonstrates how an appropriately designed partial index can reduce the amount of data PostgreSQL needs to examine for frequently filtered reports.

---

## 4. Java Transaction Performance Benchmark

The banking transaction processing system was benchmarked using Java, PostgreSQL, JDBC, and HikariCP connection pooling.

### Test Configuration

- Total transaction attempts per configuration: 50,000
- Worker thread configurations: 1, 5, 10, and 20
- Transaction type: Deposit
- Transaction amount: INR 1.00
- Database: PostgreSQL (`banking_test_db`)
- Connection pool: HikariCP
- Money representation: Java `BigDecimal`

### Final Benchmark Results

| Worker Threads | Attempts | Successful | Failed | Execution Time | Average Latency | Throughput | Total Balance |
|---:|---:|---:|---:|---:|---:|---:|---:|
| 1 | 50,000 | 50,000 | 0 | 104.85 sec | 2.090 ms | 476.87 tx/sec | INR 50,000.00 |
| 5 | 50,000 | 50,000 | 0 | 31.48 sec | 3.032 ms | 1,588.19 tx/sec | INR 50,000.00 |
| 10 | 50,000 | 50,000 | 0 | 13.63 sec | 2.675 ms | 3,667.16 tx/sec | INR 50,000.00 |
| 20 | 50,000 | 50,000 | 0 | 15.42 sec | 5.420 ms | 3,242.07 tx/sec | INR 50,000.00 |

### Benchmark Observations

- All four configurations completed 50,000 transaction attempts successfully, with zero failures.
- The highest throughput was achieved with 10 worker threads at 3,667.16 transactions per second.
- Increasing workers from 1 to 10 significantly improved throughput.
- Throughput decreased at 20 workers, indicating additional concurrency and database contention overhead.
- Average latency increased to 5.420 ms at 20 workers, suggesting increased resource contention.
- The final account balance was INR 50,000.00 for every configuration, confirming transaction balance integrity.

### Throughput Analysis

The benchmark shows that increasing the number of worker threads improves transaction throughput up to a certain point.

The 10-worker configuration achieved the highest measured throughput. Increasing the worker count to 20 did not provide further improvement.

This suggests that database operations, connection-pool capacity, and concurrent transaction processing introduce additional overhead at higher concurrency levels.

### Conclusion

The benchmark indicates that increasing concurrency improves transaction throughput up to an optimal point. In this test environment, 10 worker threads provided the best throughput.

All 200,000 transaction attempts across the four benchmark configurations completed successfully, with no failures and the expected final balances.

These results are specific to the test environment and workload. Production performance may vary depending on database configuration, hardware, connection-pool settings, and transaction workload.

---

## 5. Overall Conclusion

The SQL and Java performance analysis demonstrates that the Banking Transaction Processing System can execute reporting queries efficiently and process concurrent financial transactions while maintaining balance integrity.

The implementation combines database constraints, transaction management, row-level locking, idempotency, and connection pooling to support reliable transaction processing.

The benchmark results also demonstrate that concurrency improves throughput up to a point, after which additional worker threads can introduce contention and reduce performance.