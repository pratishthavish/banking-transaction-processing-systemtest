# System Architecture

## Multi-Threaded Banking Transaction Processing System

### 1. Architecture Diagram

```mermaid
flowchart TD
    A[Admin / Customer Browser] --> B[Banking HTTP Server]
    B --> C[Bounded Thread Pool]
    C --> D[Request Handling and Authorization]

    D --> E[Authentication and Session Management]
    E --> F[AuthService]
    E --> G[Admin and Customer Session Managers]

    D --> H[Service Layer]
    H --> I[Bank Service]
    H --> J[Admin Dashboard Service]
    H --> K[Admin Reports Service]

    I --> L[Account Repository]
    I --> M[Transaction Repository]
    I --> N[Audit Repository]

    J --> O[Dashboard Repository]
    K --> P[Reports Repository]

    L --> Q[HikariCP Connection Pool]
    M --> Q
    N --> Q
    O --> Q
    P --> Q

    Q --> R[(PostgreSQL Database)]

    B --> S[SLF4J + Logback]
    I --> S
    H --> S
```

### 2. Main Components

| Component | Responsibility |
|---|---|
| HTTP Server | Handles incoming HTTP requests and API endpoints. |
| Bounded Thread Pool | Processes multiple requests concurrently. |
| Authentication | Validates admin and customer login credentials. |
| Session Management | Manages admin and customer sessions and access control. |
| Service Layer | Implements banking business logic and transaction processing. |
| Repository Layer | Performs database operations using JDBC. |
| HikariCP | Manages and reuses database connections. |
| PostgreSQL | Stores customers, accounts, transactions and audit records. |
| SLF4J + Logback | Records application events, transaction results and errors. |

### 3. Transaction Processing Flow

1. A customer submits a deposit, withdrawal or transfer request.
2. The HTTP server receives the request.
3. The bounded thread pool handles the request.
4. Authentication and authorization are checked.
5. The service layer validates the transaction details and checks the idempotency key.
6. A JDBC database transaction begins.
7. Account rows are locked using `SELECT FOR UPDATE`.
8. Account balances are updated after validating account status and available funds.
9. Transaction and audit records are saved in the database.
10. The database transaction is committed.
11. The HTTP success response is returned only after the commit succeeds.

**Failure Handling:**

- If transaction processing fails, the database transaction is rolled back.
- Failed transactions are recorded with their failure reasons where applicable.
- Rejected transactions are recorded with their rejection reasons.
- Errors and transaction outcomes are written to application logs.

### 4. Concurrency and Data Integrity

- Database row-level locking protects account balances during concurrent transactions.
- Transfer operations acquire account locks in deterministic order to reduce deadlock risk.
- Database transactions ensure atomicity of money movements.
- Unique idempotency keys prevent duplicate financial processing.
- Database constraints prevent negative account balances and invalid transaction amounts.
- Transaction audit records provide traceability of processing outcomes.

### 5. Logging and Monitoring

The application uses SLF4J with Logback for structured transaction logging.

Important logged information includes:

- Timestamp and thread name.
- Transaction ID and request ID.
- Transaction operation.
- Processing result.
- Transaction duration.
- Error category and failure reason.

Logs are written to `logs/banking.log`, with rolling log files configured for retention.

Sensitive information such as passwords, PINs and password hashes is not written to application logs.

### 6. Technology Stack

- Java 21
- JDBC
- PostgreSQL
- Maven
- HikariCP
- SLF4J and Logback
- JUnit 5
- HTML, CSS and JavaScript