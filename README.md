# Banking Transaction Processing System

A multi-threaded banking transaction processing system built using **Java 21, JDBC, PostgreSQL, and Maven**. The application supports secure banking operations, concurrent transaction processing, idempotency, transaction auditing, failure tracking, and performance benchmarking.

## Features

### Core Banking Operations
- Deposit, withdrawal, and fund transfer.
- Customer account access and transaction statements.
- Balance validation and insufficient-funds protection.
- Transaction status tracking: `SUCCESS`, `FAILED`, and `REJECTED`.
- Transaction history.

### Concurrency and Transaction Integrity
- Multi-threaded transaction processing.
- Database row-level locking using `SELECT FOR UPDATE`.
- Consistent account locking order during transfers.
- Database transaction boundaries with commit and rollback.
- Idempotency keys to prevent duplicate financial operations.
- Database constraints to maintain data integrity.
- Protection against negative account balances.

### Authentication and Security
- Password hashing using PBKDF2.
- Admin and customer authentication.
- Admin and customer session management.
- Session logout and expiration handling.
- HTTP-only session cookies.
- Login attempt protection.

### Database and Reporting
- PostgreSQL integration using JDBC.
- HikariCP database connection pooling.
- Transaction auditing and failure tracking.
- SQL reports for:
  - Top 10 accounts by transaction volume.
  - Failed and rejected transactions grouped by reason.
  - Daily transaction amounts by type.
  - Accounts exceeding a specified transaction count.
  - Customer transaction history.

### Web Interface
- Admin login and dashboard.
- Admin transaction reports.
- Customer login and dashboard.
- Customer account overview and statements.
- Deposit, withdrawal, and fund transfer pages.

### Performance Testing
- Benchmarking with 50,000 transactions per worker configuration.
- Worker configurations: 1, 5, 10, and 20.
- Throughput and execution-time measurements.
- Average transaction latency measurement.
- HikariCP connection pooling.

## Technology Stack

| Technology | Purpose |
|---|---|
| Java 21 | Backend development |
| Maven | Build and dependency management |
| PostgreSQL | Relational database |
| JDBC | Database connectivity |
| HikariCP 6.3.3 | Connection pooling |
| JUnit 5.11.4 | Automated testing |
| SLF4J 2.0.17 | Logging API |
| Logback 1.5.18 | Logging implementation |
| Jackson 2.18.3 | JSON processing |
| HTML, CSS, JavaScript | Web interface |

## Project Structure

```text
banking-transaction-processing-system/
├── database/
│   ├── performance_analysis.md
│   ├── query_analysis.md
│   ├── query_analysis.txt
│   ├── reports.sql
│   ├── schema.sql
│   └── seed.sql
├── docs/
│   ├── architecture.md
│   ├── design-note.md
│   ├── er_diagram.md
│   └── sample_logs.log
├── logs/
│   └── banking.log and archived log files
├── src/
│   ├── app/
│   │   ├── CreateAdmin.java
│   │   ├── DBConnectionTest.java
│   │   ├── Main.java
│   │   ├── PerformanceBenchmark.java
│   │   └── ServerMain.java
│   ├── auth/
│   │   ├── AdminSessionManager.java
│   │   ├── AuthRepository.java
│   │   ├── AuthService.java
│   │   ├── CustomerPinRepository.java
│   │   ├── CustomerPinService.java
│   │   ├── CustomerSessionManager.java
│   │   ├── PasswordUtil.java
│   │   └── UserCredentials.java
│   ├── controller/
│   │   └── AuthController.java
│   ├── domain/
│   │   ├── Account.java
│   │   ├── Customer.java
│   │   ├── Transaction.java
│   │   └── Type.java
│   ├── dto/
│   │   ├── AccountSummary.java
│   │   ├── FailureReasonSummary.java
│   │   └── TransactionResponse.java
│   ├── exceptions/
│   │   ├── AccountNotFoundException.java
│   │   ├── DuplicateTransactionException.java
│   │   ├── InsufficientBalanceException.java
│   │   ├── InsufficientFundException.java
│   │   ├── InvalidTransactionException.java
│   │   └── ValidationException.java
│   ├── repository/
│   │   ├── AccountRepository.java
│   │   ├── AdminDashboardRepository.java
│   │   ├── AdminReportsRepository.java
│   │   ├── CustomerRepository.java
│   │   ├── FailedTransactionRepository.java
│   │   ├── TransactionAuditRepository.java
│   │   └── TransactionRepository.java
│   ├── server/
│   │   └── BankingHttpServer.java
│   ├── service/
│   │   ├── AdminDashboardService.java
│   │   ├── AdminReportsService.java
│   │   ├── BankService.java
│   │   └── impl/
│   │       └── BankServiceImpl.java
│   ├── util/
│   │   ├── DBConnection.java
│   │   └── Validation.java
│   ├── main/
│   │   └── resources/
│   │       ├── logback.xml
│   │       └── static/
│   │           ├── index.html
│   │           ├── admin/
│   │           ├── css/
│   │           ├── customer/
│   │           └── js/
│   └── test/
│       └── java/
│           ├── auth/
│           │   ├── AdminSessionManagerTest.java
│           │   └── AuthServiceTest.java
│           ├── performance/
│           │   └── TransactionBenchmark.java
│           └── service/
│               ├── ConcurrencyTest.java
│               └── IdempotencyTest.java
├── .gitignore
├── pom.xml
└── README.md
```

## Prerequisites

Install the following before running the application:

- Java Development Kit (JDK) 21 or later.
- Apache Maven.
- PostgreSQL.
- IntelliJ IDEA or another Java IDE (optional).

## Database Setup

1. Start PostgreSQL.
2. Create a database named `banking_db`.

```sql
CREATE DATABASE banking_db;
```

3. Connect to `banking_db` using pgAdmin or the PostgreSQL command-line client.
4. Execute the SQL scripts in this order:

```text
database/schema.sql
database/seed.sql
```

5. Verify that the database tables and sample data have been created.

The SQL reporting queries are available in `database/reports.sql`.

## Configuration

The application connects to PostgreSQL using JDBC and manages database connections through HikariCP.

Default database configuration:

| Setting | Value |
|---|---|
| Database | `banking_db` |
| JDBC URL | `jdbc:postgresql://localhost:5432/banking_db` |
| Username | `postgres` |
| Password | Read from `DB_PASSWORD` |

The database password is supplied through an environment variable instead of being hardcoded in the source code.

For Windows PowerShell, set the required environment variable:

```powershell
$env:DB_PASSWORD="your_postgresql_password"
```

Make sure the environment variable is set in the same terminal session used to run the application.

If your PostgreSQL database name, username, or port differs from the defaults, update the corresponding configuration in `src/util/DBConnection.java`.

## Build and Run

### Clone the Repository

```bash
git clone https://github.com/pratishthavish/banking-transaction-processing-systemtest.git
```

Navigate to the project directory:

```bash
cd banking-transaction-processing-systemtest
```

### Compile and Run Tests

```bash
mvn clean test
```

### Start the Banking Application

First, configure `DB_PASSWORD` as described above. Then run:

```bash
mvn exec:java
```

The application starts using the `app.ServerMain` entry point.

### Access the Application

Once the server starts, open:

```text
http://localhost:8080
```

Check server availability using the health endpoint:

```text
http://localhost:8080/api/health
```

### Create an Admin User

The project includes an admin creation utility:

```bash
mvn exec:java@create-admin
```

Follow the prompts provided by the utility.

## Automated Tests

The project includes the following test classes:

| Test Class | Purpose |
|---|---|
| `AuthServiceTest` | Authentication-related tests |
| `AdminSessionManagerTest` | Admin session management tests |
| `ConcurrencyTest` | Concurrent transaction and balance integrity tests |
| `IdempotencyTest` | Duplicate transaction prevention tests |

Run all automated tests:

```bash
mvn clean test
```

## Performance Benchmark

The Java benchmark processes 50,000 transactions for each worker configuration.

Run the benchmark:

```bash
mvn test-compile exec:java@benchmark
```

Worker configurations:

```text
1, 5, 10, 20
```

The benchmark measures execution time, average transaction latency, throughput, and final account balances.

### Benchmark Results

The following results are from the latest benchmark run using Java 21, PostgreSQL, JDBC, and HikariCP. Each worker configuration processed 50,000 deposit transactions.

| Worker Threads | Completed Transactions | Execution Time | Average Latency | Throughput |
|---:|---:|---:|---:|---:|
| 1 | 50,000 | 102.08 sec | 2.034 ms | 489.83 tx/sec |
| 5 | 50,000 | 22.59 sec | 2.207 ms | 2,213.46 tx/sec |
| 10 | 50,000 | 17.31 sec | 3.363 ms | 2,889.07 tx/sec |
| 20 | 50,000 | 23.40 sec | 8.873 ms | 2,136.79 tx/sec |

**Performance observations:**

- All four configurations completed 50,000 transactions.
- The highest throughput was achieved with 10 worker threads at 2,889.07 transactions per second.
- Increasing workers from 1 to 10 significantly improved throughput.
- Throughput decreased at 20 workers, indicating additional concurrency and database resource contention.
- Average latency increased at higher worker counts.
- The final account balance was INR 50,000.00 for every configuration, confirming that all expected deposits were reflected in the account balances.

In this test environment, 10 worker threads provided the best measured throughput. Increasing concurrency beyond this point did not improve performance.

These results are specific to the test environment and workload. Actual performance may vary depending on hardware, database configuration, connection-pool settings, and transaction workload.

## SQL Deliverables

The SQL scripts and database performance documentation are available in the `database/` directory.

| File | Description |
|---|---|
| `schema.sql` | Database tables, constraints, and indexes |
| `seed.sql` | Sample customers, accounts, and transactions |
| `reports.sql` | Five banking reports |
| `performance_analysis.md` | Java transaction benchmark analysis |
| `query_analysis.md` | PostgreSQL query execution plans and SQL optimization |

### SQL Performance Analysis

PostgreSQL `EXPLAIN (ANALYZE, BUFFERS)` was used to evaluate the SQL reporting queries.

The initial execution plans were measured using the `banking_db` database.

| SQL Report | Initial Execution Time |
|---|---:|
| Top 10 accounts by transaction volume | 534.336 ms |
| Failed/rejected transactions grouped by reason | 199.102 ms |
| Daily successful transaction amounts | 2,981.813 ms |

A partial index was added to optimize failed/rejected transaction queries:

```sql
CREATE INDEX idx_audit_failed_rejected
ON transaction_audit(outcome, reason)
WHERE outcome IN ('FAILED', 'REJECTED');
```

After adding this index, the failed/rejected transaction report improved to **0.312 ms**.

Detailed execution plans, buffer statistics, and optimization observations are documented in `database/query_analysis.md`.

## Logging

The application uses SLF4J and Logback for application logging.

- Logging configuration: `src/main/resources/logback.xml`
- Log output directory: `logs/`
- The `logs/` directory contains the current log and archived log files.

## Author

**Pratishtha Vishwakarma**

Java | PostgreSQL | JDBC | Multi-threaded Application Development