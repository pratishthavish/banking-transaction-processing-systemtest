
# System Architecture

## Multi-Threaded Banking Transaction Processing System

### 1. Architecture Diagram

```mermaid
flowchart TD
    A[Admin / Customer Browser] --> B[Banking HTTP Server]
    B --> C[Bounded Thread Pool]
    C --> D[Request Handling and Authentication]
    D --> E[Service Layer]

    E --> F[Bank Service]
    E --> G[Admin Dashboard Service]
    E --> H[Admin Reports Service]

    F --> I[Account Repository]
    F --> J[Transaction Repository]
    F --> K[Audit Repository]
    G --> L[Dashboard Repository]
    H --> M[Reports Repository]

    I --> N[HikariCP Connection Pool]
    J --> N
    K --> N
    L --> N
    M --> N

    N --> O[(PostgreSQL Database)]

    F --> P[SLF4J + Logback]
    B --> P
```

### 2. Main Components

| Component | Responsibility |
|---|---|
| HTTP Server | Handles incoming HTTP requests and API endpoints |
| Bounded Thread Pool | Processes multiple requests concurrently |
| Authentication | Handles admin and customer authentication and sessions |
| Service Layer | Implements banking business logic |
| Repository Layer | Performs database operations using JDBC |
| HikariCP | Manages and reuses database connections |
| PostgreSQL | Stores accounts, customers and transactions |
| SLF4J + Logback | Records application events and errors |

### 3. Transaction Processing Flow

1. A customer submits a deposit, withdrawal or transfer request.
2. The HTTP server receives and validates the request.
3. The bounded thread pool handles concurrent requests.
4. The service layer validates the transaction and checks idempotency.
5. A database transaction begins.
6. Account rows are locked using SELECT FOR UPDATE.
7. The account balance is updated and transaction records are saved.
8. Audit information is recorded.
9. The database transaction is committed.
10. The HTTP response is returned to the customer.

### 4. Concurrency and Data Integrity

- Database row-level locking protects account balances.
- Transfer operations acquire account locks in deterministic order.
- Database transactions ensure atomicity.
- Unique idempotency keys prevent duplicate financial processing.
- Database constraints prevent invalid account balances.

### 5. Technology Stack

- Java 21
- JDBC
- PostgreSQL
- Maven
- HikariCP
- SLF4J and Logback
- JUnit 5
- HTML, CSS and JavaScript
