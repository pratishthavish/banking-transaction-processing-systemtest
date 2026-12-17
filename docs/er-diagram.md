
# Entity Relationship Diagram

## Multi-Threaded Banking Transaction Processing System

### 1. ER Diagram

```mermaid
erDiagram
    CUSTOMER ||--o{ ACCOUNT : owns
    CUSTOMER ||--o| USER_CREDENTIALS : has
    ACCOUNT ||--o| CUSTOMER_PIN : secures

    ACCOUNT ||--o{ BANK_TRANSACTION : source_account
    ACCOUNT ||--o{ BANK_TRANSACTION : destination_account

    BANK_TRANSACTION ||--o{ TRANSACTION_AUDIT : generates
    BANK_TRANSACTION ||--o| FAILED_TRANSACTION : records

    CUSTOMER {
        VARCHAR customer_id PK
        VARCHAR name
        VARCHAR email UK
        TIMESTAMP created_at
    }

    ACCOUNT {
        VARCHAR account_no PK
        VARCHAR customer_id FK
        NUMERIC balance
        VARCHAR account_type
        VARCHAR status
        TIMESTAMP created_at
    }

    BANK_TRANSACTION {
        VARCHAR transaction_id PK
        VARCHAR idempotency_key UK
        VARCHAR transaction_type
        VARCHAR source_account_no FK
        VARCHAR destination_account_no FK
        NUMERIC amount
        VARCHAR status
        VARCHAR description
        TIMESTAMP created_at
    }

    TRANSACTION_AUDIT {
        BIGINT audit_id PK
        VARCHAR transaction_id FK
        VARCHAR outcome
        VARCHAR reason
        TIMESTAMP created_at
    }

    FAILED_TRANSACTION {
        BIGINT failed_id PK
        VARCHAR transaction_id FK, UK
        VARCHAR failure_reason
        TIMESTAMP created_at
    }

    CUSTOMER_PIN {
        VARCHAR account_no PK, FK
        VARCHAR pin_hash
        INTEGER failed_attempts
        TIMESTAMP locked_until
        TIMESTAMP pin_set_at
        TIMESTAMP created_at
        TIMESTAMP updated_at
    }

    USER_CREDENTIALS {
        BIGINT user_id PK
        VARCHAR customer_id FK, UK
        VARCHAR username UK
        VARCHAR password_hash
        VARCHAR role
        VARCHAR status
        TIMESTAMP created_at
    }
```

### 2. Entity Descriptions

| Entity | Purpose |
|---|---|
| CUSTOMER | Stores customer information. |
| ACCOUNT | Stores account details, balance and status. |
| BANK_TRANSACTION | Stores deposit, withdrawal and transfer requests. |
| TRANSACTION_AUDIT | Maintains transaction processing outcomes and reasons. |
| FAILED_TRANSACTION | Stores failure details for investigation. |
| CUSTOMER_PIN | Stores securely hashed customer PINs and lockout information. |
| USER_CREDENTIALS | Stores login credentials and user roles. |

### 3. Relationships

1. One customer can own multiple accounts.
2. A customer can have one user credential.
3. An account can have one customer PIN record.
4. An account can appear in multiple transactions as a source account.
5. An account can appear in multiple transactions as a destination account.
6. One transaction can generate multiple audit records.
7. A failed transaction can have at most one corresponding failure record.

### 4. Database Integrity

- Primary keys uniquely identify records.
- Foreign keys maintain referential integrity.
- Unique constraints prevent duplicate usernames, emails and idempotency keys.
- CHECK constraints validate balances, amounts, statuses and account types.
- Indexes improve account lookup and transaction reporting performance.
