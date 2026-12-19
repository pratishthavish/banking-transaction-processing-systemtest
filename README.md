# Banking Transaction Processing System

A Java-based banking transaction processing system built with PostgreSQL and JDBC. The project focuses on secure money movement, transaction integrity, concurrency handling, idempotency, authentication, and performance analysis.

## Features

- Deposit, withdrawal, and fund transfer operations.
- Accurate monetary calculations using Java `BigDecimal`.
- PostgreSQL database integration using JDBC.
- Atomic transactions with commit and rollback.
- Concurrent transaction processing using database row-level locking.
- Idempotency protection to prevent duplicate financial operations.
- Account validation and prevention of negative balances.
- Transaction status tracking: `SUCCESS`, `FAILED`, and `REJECTED`.
- Transaction audit records and failed transaction tracking.
- Custom exception handling.
- Structured application logging using SLF4J and Logback.
- Connection pooling using HikariCP.
- Admin and customer authentication.
- Password hashing using PBKDF2.
- Customer session management and account isolation.
- PIN-based customer authentication with lockout protection.
- HTTP API and web-based admin/customer interfaces.
- SQL reports and query performance analysis.
- Automated unit, integration, concurrency, and idempotency tests.

## Technology Stack

| Technology | Purpose |
|---|---|
| Java 21 | Application development |
| PostgreSQL | Relational database |
| JDBC | Database connectivity |
| Maven | Build and dependency management |
| HikariCP | Database connection pooling |
| JUnit 5 | Automated testing |
| SLF4J and Logback | Application logging |
| Jackson | JSON processing |
| HTML, CSS, JavaScript | Web interfaces |

## Project Structure

```text
banking-transaction-processing-system/
|
|-- database/
|   |-- schema.sql
|   |-- seed.sql
|   |-- reports.sql
|   |-- query_analysis.md
|   |-- query_analysis.txt
|   |-- performance_analysis.md
|
|-- docs/
|   |-- architecture.md
|   |-- design-note.md
|   |-- er_diagram.md
|   |-- sample_logs.log
|
|-- src/
|   |-- app/
|   |-- auth/
|   |-- config/
|   |-- controller/
|   |-- exception/
|   |-- model/
|   |-- repository/
|   |-- security/
|   |-- server/
|   |-- service/
|   |-- util/
|   |
|   |-- test/
|       |-- java/
|           |-- auth/
|           |-- performance/
|           |-- service/
|
|-- logs/
|-- pom.xml
|-- README.md
```

## Prerequisites

Install the following software:

- Java JDK 21 or later
- Apache Maven
- PostgreSQL
- IntelliJ IDEA or another Java IDE

Verify Java and Maven installation:

```powershell
java -version
mvn -version
```

## Database Setup

### 1. Create the databases

Start PostgreSQL and connect using pgAdmin or the PostgreSQL command line.

Create the application and test databases:

```sql
CREATE DATABASE banking_db;
CREATE DATABASE banking_test_db;
```

These commands are for first-time setup. If the databases already exist, do not create them again.

### 2. Configure database credentials

In PowerShell, set the PostgreSQL password:

```powershell
$env:DB_PASSWORD="your_postgresql_password"
```

Replace the example with your own PostgreSQL password. Do not commit real credentials to GitHub.

The application uses the following environment variables:

| Variable | Purpose | Default |
|---|---|---|
| `DB_PASSWORD` | PostgreSQL password | Required |
| `DB_URL` | PostgreSQL JDBC connection URL | `jdbc:postgresql://localhost:5432/banking_db` |
| `DB_POOL_SIZE` | Maximum HikariCP connection pool size | `20` |
| `DB_MIN_IDLE` | Minimum idle connections | `2` |
| `RAHUL_INITIAL_PIN` | Optional initial PIN for account `AC000001` | Not set |
| `PRIYA_INITIAL_PIN` | Optional initial PIN for account `AC000002` | Not set |

The application uses PostgreSQL user `postgres`.

### 3. Initialize the application database

From the project root, execute:

```powershell
psql -U postgres -h localhost -p 5432 -d banking_db -v ON_ERROR_STOP=1 -f ".\database\schema.sql"
```

Then load the sample data:

```powershell
psql -U postgres -h localhost -p 5432 -d banking_db -v ON_ERROR_STOP=1 -f ".\database\seed.sql"
```

The schema creates the required tables, constraints, and indexes. The seed file inserts sample customers, accounts, transactions, and related records.

If `psql` is not available in PATH, use the full path to your PostgreSQL installation's `psql.exe`.

### 4. Initialize the test database

The automated tests use a separate database named `banking_test_db`.

Execute the schema against that database:

```powershell
psql -U postgres -h localhost -p 5432 -d banking_test_db -v ON_ERROR_STOP=1 -f ".\database\schema.sql"
```

The Maven Surefire configuration automatically sets the test database URL to:

```text
jdbc:postgresql://localhost:5432/banking_test_db
```

The test database does not need the sample seed data unless a particular test requires it.

## Creating the Administrator Account

After initializing `banking_db` and configuring `DB_PASSWORD`, create an administrator account:

```powershell
mvn exec:java@create-admin
```

The application interactively asks for:

- Admin username
- Admin password (minimum 12 characters)

The password is processed by the authentication service before storage. Do not put administrator credentials in source code or commit them to the repository.

Create the administrator account only once for each database.

## Running the Application

Open a terminal in the project directory.

Compile the application:

```powershell
mvn clean compile
```

Start the HTTP server:

```powershell
mvn exec:java
```

The server starts at:

```text
http://localhost:8080
```

Health endpoint:

```text
http://localhost:8080/api/health
```

The application uses `banking_db` by default. To use a different database, configure `DB_URL` before starting the application.

### Optional: Configure demo customer PINs

For first-time PIN setup, configure the optional environment variables before starting the application:

```powershell
$env:RAHUL_INITIAL_PIN="your_four_digit_pin"
$env:PRIYA_INITIAL_PIN="your_four_digit_pin"
```

Each PIN must contain exactly four digits. These variables are optional. If they are not configured, initial PIN setup is skipped.

The PIN setup is performed only if the account does not already have a configured PIN. Do not publish real PINs in this repository.

## Running Automated Tests

Execute the complete test suite:

```powershell
mvn clean test
```

Ensure `banking_test_db` has been initialized and `DB_PASSWORD` is set before running the tests.

The tests cover:

- Authentication and password validation.
- Admin session management.
- Concurrent withdrawals and balance integrity.
- Idempotency and duplicate transaction prevention.
- Transaction rollback and failure handling.

## Database Reports

SQL reports are available in:

```text
database/reports.sql
```

The reports include:

1. Top 10 accounts by transaction volume.
2. Failed and rejected transactions grouped by reason.
3. Daily transaction amounts by transaction type.
4. Accounts with transaction counts above a specified threshold.
5. Customer transaction history.

## SQL Query Performance Analysis

SQL execution plans and query performance analysis are documented in:

```text
database/query_analysis.md
database/query_analysis.txt
database/performance_analysis.md
```

The analysis includes `EXPLAIN ANALYZE` results for report queries, execution plans, index usage, and query optimization observations.

## Transaction Performance Benchmark

The system includes a transaction benchmark that processes 50,000 deposit attempts using different worker thread configurations.

Run the benchmark:

```powershell
mvn test-compile exec:java@benchmark
```

### Benchmark Results

The following results are from the latest benchmark run using Java 21, PostgreSQL, JDBC, and HikariCP. Each worker configuration processed 50,000 deposit attempts.

| Worker Threads | Attempts | Successful | Failed | Execution Time | Average Latency | Throughput |
|---:|---:|---:|---:|---:|---:|---:|
| 1 | 50,000 | 50,000 | 0 | 104.85 sec | 2.090 ms | 476.87 tx/sec |
| 5 | 50,000 | 50,000 | 0 | 31.48 sec | 3.032 ms | 1,588.19 tx/sec |
| 10 | 50,000 | 50,000 | 0 | 13.63 sec | 2.675 ms | 3,667.16 tx/sec |
| 20 | 50,000 | 50,000 | 0 | 15.42 sec | 5.420 ms | 3,242.07 tx/sec |

**Performance observations:**

- All four configurations processed 50,000 attempts successfully, with zero failures.
- The highest throughput was achieved with 10 worker threads at 3,667.16 transactions per second.
- Increasing workers from 1 to 10 significantly improved throughput.
- Throughput decreased at 20 workers, indicating additional concurrency and database resource contention.
- Average latency was highest at 20 workers.
- The final account balance was INR 50,000.00 for every configuration, confirming that all expected deposits were reflected in the account balances.

In this test environment, 10 worker threads provided the best measured throughput. Increasing concurrency beyond this point did not improve performance.

These results are specific to the test environment and workload. Actual performance may vary depending on hardware, database configuration, connection-pool settings, and transaction workload.

## Logging

The application uses SLF4J with Logback for structured application logging.

Logs capture relevant transaction information, including:

- Timestamp
- Transaction ID
- Account information
- Operation
- Thread information
- Transaction result
- Execution duration
- Error category

Log configuration is available in:

```text
src/main/resources/logback.xml
```

Generated logs are stored in the `logs/` directory. Sensitive information such as passwords and PINs should not be logged.

## Documentation

Additional project documentation is available in the `docs/` directory:

| Document | Description |
|---|---|
| `architecture.md` | System architecture and component overview |
| `design-note.md` | Design decisions and implementation details |
| `er_diagram.md` | Database entity relationship diagram |
| `sample_logs.log` | Example application log output |

## Transaction Integrity and Concurrency

The system uses PostgreSQL transactions and row-level locking to maintain account balance integrity.

- Deposits and withdrawals execute within database transactions.
- Transfers lock accounts in a consistent order to reduce deadlock risk.
- Withdrawals are rejected when sufficient funds are unavailable.
- Database constraints prevent negative account balances.
- Failed operations are rolled back.
- Idempotency keys prevent duplicate financial impact.
- Transaction audit records provide traceability.

## Security

- Passwords are hashed using PBKDF2.
- Customer authentication uses PIN validation.
- Customer sessions use HTTP-only cookies.
- Session expiration and logout invalidation are supported.
- Customer account access is restricted to the authenticated customer.
- PIN lockout protection helps prevent repeated unauthorized attempts.
- Database credentials are supplied through environment variables.

## Future Improvements

- Add more comprehensive integration and API tests.
- Introduce additional monitoring and metrics.
- Improve scalability testing with larger datasets.
- Add deployment automation and production configuration.
- Expand security testing and audit capabilities.

## Author

Developed as a Java banking transaction processing project demonstrating database management, concurrency, transaction integrity, authentication, testing, and performance analysis.