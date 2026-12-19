# Entity Relationship Diagram (ERD)

This diagram represents the PostgreSQL database structure of the Banking Transaction Processing System.

## ER Diagram

```mermaid
erDiagram
    CUSTOMER ||--o{ ACCOUNT : owns
    CUSTOMER ||--o| USER_CREDENTIALS : has
    ACCOUNT ||--o| CUSTOMER_PIN : secures
    ACCOUNT ||--o{ BANK_TRANSACTION : source
    ACCOUNT ||--o{ BANK_TRANSACTION : destination
    BANK_TRANSACTION ||--o{ TRANSACTION_AUDIT : records
    BANK_TRANSACTION ||--o| FAILED_TRANSACTION : may_have

    CUSTOMER {
        varchar customer_id PK
        varchar name
        varchar email UK
        timestamp created_at
    }

    ACCOUNT {
        varchar account_no PK
        varchar customer_id FK
        numeric balance
        varchar account_type
        varchar status
        timestamp created_at
    }

    BANK_TRANSACTION {
        varchar transaction_id PK
        varchar idempotency_key UK
        varchar transaction_type
        varchar source_account_no FK
        varchar destination_account_no FK
        numeric amount
        varchar status
        varchar description
        timestamp created_at
    }

    TRANSACTION_AUDIT {
        bigint audit_id PK
        varchar transaction_id FK
        varchar outcome
        varchar reason
        timestamp created_at
    }

    FAILED_TRANSACTION {
        bigint failed_id PK
        varchar transaction_id FK, UK
        varchar failure_reason
        timestamp created_at
    }

    CUSTOMER_PIN {
        varchar account_no PK, FK
        varchar pin_hash
        integer failed_attempts
        timestamp locked_until
        timestamp pin_set_at
        timestamp created_at
        timestamp updated_at
    }

    USER_CREDENTIALS {
        bigint user_id PK
        varchar customer_id FK, UK
        varchar username UK
        varchar password_hash
        varchar role
        varchar status
        timestamp created_at
    }
```

## Relationship Description

1. **Customer – Account:** One customer can own multiple accounts. Each account belongs to one customer.
2. **Customer – User Credentials:** A customer can have one customer login. Admin credentials do not require a customer ID.
3. **Account – Customer PIN:** An account can have one PIN record. The PIN record is linked to its account.
4. **Account – Bank Transaction:** An account can be referenced as the source or destination in multiple transactions.
5. **Bank Transaction – Transaction Audit:** A transaction can have multiple audit records.
6. **Bank Transaction – Failed Transaction:** A transaction can have at most one failed transaction record.

## Database Integrity

- Primary keys uniquely identify records.
- Foreign keys maintain relationships between tables.
- Account balance must never be negative.
- Transaction amount must be greater than zero.
- Transaction type is restricted to `DEPOSIT`, `WITHDRAW`, or `TRANSFER`.
- Transaction status is restricted to `SUCCESS`, `FAILED`, or `REJECTED`.
- Idempotency keys are unique to prevent duplicate financial processing.
- Indexes improve account lookup, transaction history, and reporting performance.
