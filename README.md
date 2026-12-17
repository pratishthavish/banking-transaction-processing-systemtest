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
|
├── database/
│   ├── performance_analysis.md
│   ├── reports.sql
│   ├── schema.sql
│   └── seed.sql
|
├── logs/
│   ├── banking.log
│   └── archived log files
|
├── src/
│   ├── app/
│   │   ├── CreateAdmin.java
│   │   ├── DBConnectionTest.java
│   │   ├── Main.java
│   │   ├── PerformanceBenchmark.java
│   │   └── ServerMain.java
│   │
│   ├── auth/
│   │   ├── AdminSessionManager.java
│   │   ├── AuthRepository.java
│   │   ├── AuthService.java
│   │   ├── CustomerPinRepository.java
│   │   ├── CustomerPinService.java
│   │   ├── CustomerSessionManager.java
│   │   ├── PasswordUtil.java
│   │   └── UserCredentials.java
│   │
│   ├── controller/
│   │   └── AuthController.java
│   │
│   ├── domain/
│   │   ├── Account.java
│   │   ├── Customer.java
│   │   ├── Transaction.java
│   │   └── Type.java
│   │
│   ├── dto/
│   │   ├── AccountSummary.java
│   │   ├── FailureReasonSummary.java
│   │   └── TransactionResponse.java
│   │
│   ├── exceptions/
│   │   ├── AccountNotFoundException.java
│   │   ├── InsufficientFundException.java
│   │   └── ValidationException.java
│   │
│   ├── repository/
│   │   ├── AccountRepository.java
│   │   ├── AdminDashboardRepository.java
│   │   ├── AdminReportsRepository.java
│   │   ├── CustomerRepository.java
│   │   ├── FailedTransactionRepository.java
│   │   ├── TransactionAuditRepository.java
│   │   └── TransactionRepository.java
│   │
│   ├── server/
│   │   └── BankingHttpServer.java
│   │
│   ├── service/
│   │   ├── AdminDashboardService.java
│   │   ├── AdminReportsService.java
│   │   ├── BankService.java
│   │   └── impl/
│   │       └── BankServiceImpl.java
│   │
│   ├── util/
│   │   ├── DBConnection.java
│   │   └── Validation.java
│   │
│   ├── main/
│   │   └── resources/
│   │       ├── logback.xml
│   │       └── static/
│   │           ├── index.html
│   │           ├── admin/
│   │           │   ├── dashboard.html
│   │           │   ├── dashboard.js
│   │           │   ├── login.html
│   │           │   └── reports.html
│   │           ├── css/
│   │           │   ├── admin.css
│   │           │   ├── customer.css
│   │           │   └── style.css
│   │           ├── customer/
│   │           │   ├── accounts.html
│   │           │   ├── dashboard.html
│   │           │   ├── deposit.html
│   │           │   ├── login.html
│   │           │   ├── statement.html
│   │           │   ├── transfer.html
│   │           │   └── withdraw.html
│   │           └── js/
│   │               ├── common.js
│   │               ├── customer-transactions.js
│   │               ├── customer.js
│   │               └── reports.js
│   │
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
│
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

The following results were recorded using Java, PostgreSQL, JDBC, and HikariCP.

| Worker Threads | Completed Transactions | Execution Time | Average Latency | Throughput |
|---:|---:|---:|---:|---:|
| 1 | 50,000 | 104.93 sec | 2.092 ms | 476.50 tx/sec |
| 5 | 50,000 | 24.63 sec | 2.447 ms | 2,030.04 tx/sec |
| 10 | 50,000 | 17.03 sec | 3.330 ms | 2,936.06 tx/sec |
| 20 | 50,000 | 18.71 sec | 7.182 ms | 2,672.61 tx/sec |

**Performance observations:**

- All four configurations completed 50,000 transactions successfully.
- The highest throughput was achieved with 10 worker threads at 2,936.06 transactions per second.
- Increasing workers from 1 to 10 significantly improved throughput.
- Throughput decreased at 20 workers, indicating additional concurrency and database contention overhead.
- Average latency increased with higher worker counts.
- The final account balance was ₹50,000.00 for every configuration, confirming transaction balance integrity.

In this test environment, 10 worker threads provided the best measured throughput. Increasing concurrency beyond this point did not improve performance.

These results are specific to the test environment and workload. Actual performance may vary depending on hardware, database configuration, connection-pool settings, and transaction workload.

## SQL Deliverables

The SQL scripts and performance analysis are available in the `database/` directory.

| File | Description |
|---|---|
| `schema.sql` | Database tables, constraints, and indexes |
| `seed.sql` | Sample customers, accounts, and transactions |
| `reports.sql` | Five banking reports |
| `performance_analysis.md` | SQL execution plans and performance observations |

### SQL Performance Analysis

PostgreSQL `EXPLAIN ANALYZE` with `BUFFERS` was used to examine three reporting queries.

The SQL analysis was performed using the `banking_schema_test` database. The Java transaction benchmark used `banking_db`.

The recorded SQL query execution times were:

| Query | Execution Time |
|---|---:|
| Top 10 accounts by transaction volume | 0.606 ms |
| Failed transactions grouped by reason | 0.138 ms |
| Daily transaction amount by type | 0.387 ms |

All three queries executed successfully in the test run. PostgreSQL selected sequential scans for the small test dataset. Indexes may become more beneficial as transaction volume increases.

Detailed execution plans and observations are documented in `database/performance_analysis.md`.

## Logging

The application uses SLF4J and Logback for application logging.

- Logging configuration: `src/main/resources/logback.xml`
- Log output directory: `logs/`
- The `logs/` directory contains the current log and archived log files.

## Author

**Pratishtha Vishwakarma**

Java | PostgreSQL | JDBC | Multi-threaded Application Development
