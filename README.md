# Banking Transaction Processing System

A multi-threaded banking transaction processing system built using **Java 21, JDBC, PostgreSQL, and Maven**. The application supports secure banking operations, concurrent transaction processing, idempotency, transaction auditing, and performance benchmarking.

## Features

### Core Banking Operations
- Deposit, withdrawal, and fund transfer.
- Account and customer management.
- Balance validation and insufficient-funds protection.
- Transaction status tracking: `SUCCESS`, `FAILED`, and `REJECTED`.
- Transaction history and account statements.

### Concurrency and Transaction Integrity
- Multi-threaded transaction processing.
- Database row-level locking using `SELECT FOR UPDATE`.
- Consistent account locking order during transfers.
- Transaction boundaries with commit and rollback.
- Idempotency keys to prevent duplicate financial operations.
- Database constraints to maintain data integrity.

### Authentication and Security
- Password hashing using PBKDF2.
- Admin and customer authentication.
- Session management and logout handling.
- HTTP-only session cookies.
- Login attempt protection.

### Database and Reporting
- PostgreSQL integration using JDBC.
- HikariCP connection pooling.
- Transaction auditing and failure tracking.
- SQL reports for:
  - Top 10 accounts by transaction volume.
  - Failed and rejected transactions grouped by reason.
  - Daily transaction amounts by type.
  - Accounts exceeding a specified transaction count.
  - Complete customer transaction history.

### Performance Testing
- Benchmarking with 50,000 transactions per worker configuration.
- Worker configurations: 1, 5, 10, and 20.
- Throughput and execution-time measurements.
- Average transaction latency measurement.
- Connection pool monitoring.

## Technology Stack

| Technology | Purpose |
|---|---|
| Java 21 | Backend development |
| Maven | Build and dependency management |
| PostgreSQL | Relational database |
| JDBC | Database connectivity |
| HikariCP | Connection pooling |
| JUnit 5 | Automated testing |
| SLF4J + Logback | Application logging |
| HTML, CSS, JavaScript | Web interface |

## Project Structure

```text
banking-transaction-processing-system/
│
├── database/
│   ├── schema.sql
│   ├── seed.sql
│   ├── reports.sql
│   └── performance_analysis.md
│
├── logs/
│
├── src/
│   ├── app/
│   ├── auth/
│   ├── controller/
│   ├── domain/
│   ├── dto/
│   ├── exceptions/
│   ├── repository/
│   ├── server/
│   ├── service/
│   ├── util/
│   ├── main/
│   │   └── resources/
│   │       ├── logback.xml
│   │       └── static/
│   └── test/
│       └── java/
│           ├── auth/
│           ├── performance/
│           └── service/
│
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

5. Verify that the tables and sample data have been created.

The SQL reporting queries are available in `database/reports.sql`.

## Configuration

The application connects to PostgreSQL using JDBC and manages database connections through HikariCP.

The default database configuration is:

| Setting | Value |
|---|---|
| Database | `banking_db` |
| JDBC URL | `jdbc:postgresql://localhost:5432/banking_db` |
| Username | `postgres` |
| Password | Read from `DB_PASSWORD` |

The database password is supplied through an environment variable rather than being hardcoded in the source code.

For Windows PowerShell, set the required variable:

```powershell
$env:DB_PASSWORD="your_postgresql_password"
```

Optional connection pool settings:

```powershell
$env:DB_POOL_SIZE="20"
$env:DB_MIN_IDLE="2"
```

If these optional variables are not set, the application uses the default values shown above.

Make sure the environment variables are set in the same terminal session used to run the application.

If your PostgreSQL database name, username, or port differs from the defaults, update the corresponding configuration in `src/util/DBConnection.java`.

## Build and Run

Clone the repository:

```bash
git clone https://github.com/pratishthavish/banking-transaction-processing-systemtest.git
```

Navigate to the project directory:

```bash
cd banking-transaction-processing-systemtest
```

Build the project and run the automated tests:

```bash
mvn clean test
```

Start the banking application:

```bash
mvn exec:java
```

### Access the Application

Once the server starts, open:

```text
http://localhost:8080
```

Check server availability using the health endpoint:

```text
http://localhost:8080/api/health
```

### Optional Demo PIN Configuration

For initial PIN setup of the demo customer accounts, set these environment variables before starting the server:

```powershell
$env:RAHUL_INITIAL_PIN="1234"
$env:PRIYA_INITIAL_PIN="5678"
```

Each PIN must contain exactly four digits. If these variables are not configured, initial PIN setup is skipped.

The example PINs above are for local demonstration only. Use your own test values.

## Automated Tests

The project includes:

- `AuthServiceTest` – authentication-related tests.
- `ConcurrencyTest` – concurrent withdrawal and balance integrity tests.
- `IdempotencyTest` – duplicate transaction prevention tests.

Run all tests using:

```bash
mvn clean test
```

## Performance Benchmark

The benchmark processes 50,000 transactions for each worker configuration.

Run it using:

```bash
mvn test-compile exec:java@benchmark
```

Worker configurations:

```text
1, 5, 10, 20
```

The benchmark measures execution time, average latency, throughput, and final account balances.

### Benchmark Results

The following results were recorded across two runs using a connection pool size of 20.

| Workers | Run 1 (TPS) | Run 2 (TPS) | Average TPS |
|---:|---:|---:|---:|
| 1 | 833.99 | 897.53 | 865.76 |
| 5 | 1,140.99 | 1,346.06 | 1,243.53 |
| 10 | 1,544.09 | 1,804.27 | 1,674.18 |
| 20 | 1,812.78 | 1,609.56 | 1,711.17 |

**Performance observations:**
- Throughput increased as the worker count increased from 1 to 10.
- Increasing workers from 10 to 20 provided a smaller average throughput improvement.
- Higher worker counts also increased average transaction latency.
- Database and connection pool contention may contribute to the reduced performance gains at higher concurrency.

Each worker configuration uses separate accounts, so these results measure concurrent transaction throughput rather than heavy contention on a single account.

All benchmark configurations completed with the expected final account balances.

Performance results and SQL query analysis are also documented in:

```text
database/performance_analysis.md
```

Run the benchmark against a separate test database when possible, since it creates transaction data.

## SQL Deliverables

| File | Description |
|---|---|
| `schema.sql` | Database tables, constraints, and indexes |
| `seed.sql` | Sample customers, accounts, and transactions |
| `reports.sql` | Five required banking reports |
| `performance_analysis.md` | SQL execution plans and performance observations |

## Author

**Pratishtha Vishwakarma**

Java | PostgreSQL | JDBC | Multi-threaded Application Development