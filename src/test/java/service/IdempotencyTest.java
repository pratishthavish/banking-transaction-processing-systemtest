package service;
import domain.Account;
import domain.Customer;
import org.junit.jupiter.api.Test;
import repository.AccountRepository;
import repository.CustomerRepository;
import service.impl.BankServiceImpl;
import java.math.BigDecimal;
import java.util.UUID;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import util.DBConnection;
import static org.junit.jupiter.api.Assertions.*;

class IdempotencyTest {
    @Test
    void NoduplicateDeposit() {
        AccountRepository accountRepository = new AccountRepository();
        CustomerRepository customerRepository = new CustomerRepository();
        BankServiceImpl bankService = new BankServiceImpl();
        String customerId = UUID.randomUUID().toString();
        Customer customer = new Customer(customerId, "Idempotency Test Customer", "idempotency" + customerId + "@example.com");
        customerRepository.save(customer);
        String accountNumber = "IT" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        Account account = new Account(accountNumber, customerId, new BigDecimal("1000.00"), "SAVINGS");
        accountRepository.save(account);
        String idempotencyKey = UUID.randomUUID().toString();
        bankService.deposit(accountNumber, new BigDecimal("500.00"), "Idempotency Test Deposit", idempotencyKey);
        bankService.deposit(accountNumber, new BigDecimal("500.00"), "Idempotency Test Deposit", idempotencyKey);
        BigDecimal finalBalance = accountRepository.findByNumber(accountNumber).orElseThrow().getBalance();
        assertEquals(0, finalBalance.compareTo(new BigDecimal("1500.00")), "Duplicate deposit should not increase the balance twice");
    }

    @Test
    void rejectSameIdempotencyKeyWithDifferentAmount() {
        AccountRepository accountRepository = new AccountRepository();
        CustomerRepository customerRepository = new CustomerRepository();
        BankServiceImpl bankService = new BankServiceImpl();
        String customerId = UUID.randomUUID().toString();
        Customer customer = new Customer(customerId, "Idempotency Test Customer", "idempotency" + customerId + "@example.com");
        customerRepository.save(customer);
        String accountNumber = "IT" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        Account account = new Account(accountNumber, customerId, new BigDecimal("1000.00"), "SAVINGS");
        accountRepository.save(account);
        String idempotencyKey = UUID.randomUUID().toString();
        bankService.deposit(accountNumber, new BigDecimal("500.00"), "Idempotency Test Deposit", idempotencyKey);
        assertThrows(RuntimeException.class, () -> bankService.deposit(accountNumber, new BigDecimal("700.00"), "Idempotency Test Deposit", idempotencyKey));
        BigDecimal finalBalance = accountRepository.findByNumber(accountNumber).orElseThrow().getBalance();
        assertEquals(0, finalBalance.compareTo(new BigDecimal("1500.00")), "A different request using the same key must not change the balance");
    }

    @Test
    void concurrentDuplicateDeposits() throws Exception {
        AccountRepository accountRepository = new AccountRepository();
        CustomerRepository customerRepository = new CustomerRepository();
        BankServiceImpl bankService = new BankServiceImpl();
        String customerId = UUID.randomUUID().toString();
        Customer customer = new Customer(customerId, "Concurrent Idempotency Customer", "concurrent" + customerId + "@example.com");
        customerRepository.save(customer);
        String accountNumber = "IT" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        Account account = new Account(accountNumber, customerId, new BigDecimal("1000.00"), "SAVINGS");
        accountRepository.save(account);
        String idempotencyKey = UUID.randomUUID().toString();
        int requestCount = 10;
        ExecutorService executor = Executors.newFixedThreadPool(requestCount);
        CountDownLatch ready = new CountDownLatch(requestCount);
        CountDownLatch start = new CountDownLatch(1);

        try {
            List<Future<?>> results = new ArrayList<>();
            for (int i = 0; i < requestCount; i++) {
                Future<?> result = executor.submit(() -> {
                    ready.countDown();
                    try {
                        start.await();
                        bankService.deposit(accountNumber, new BigDecimal("500.00"), "Concurrent Idempotency Deposit", idempotencyKey);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        throw new RuntimeException(e);
                    }
                });
                results.add(result);
            }
            ready.await();
            start.countDown();
            for (Future<?> result : results) result.get();
            BigDecimal finalBalance = accountRepository.findByNumber(accountNumber).orElseThrow().getBalance();
            assertEquals(0, finalBalance.compareTo(new BigDecimal("1500.00")), "Concurrent duplicate deposits should be processed only once");
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void rejectedTxnRequiresNewIdempotencyKeyForRetry() {
        AccountRepository accountRepository = new AccountRepository();
        CustomerRepository customerRepository = new CustomerRepository();
        BankServiceImpl bankService = new BankServiceImpl();
        String customerId = UUID.randomUUID().toString();
        Customer customer = new Customer(customerId, "Retry Test Customer", "retry" + customerId + "@example.com");
        customerRepository.save(customer);
        String accountNumber = "IT" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        Account account = new Account(accountNumber, customerId, new BigDecimal("500.00"), "SAVINGS");
        accountRepository.save(account);
        String originalKey = UUID.randomUUID().toString();

        assertThrows(RuntimeException.class, () -> bankService.withdraw(accountNumber, new BigDecimal("1000.00"), "Retry Test Withdrawal", originalKey));
        assertThrows(RuntimeException.class, () -> bankService.withdraw(accountNumber, new BigDecimal("1000.00"), "Retry Test Withdrawal", originalKey));

        bankService.deposit(accountNumber, new BigDecimal("1000.00"), "Adding funds", UUID.randomUUID().toString());
        bankService.withdraw(accountNumber, new BigDecimal("1000.00"), "Retry Test Withdrawal", UUID.randomUUID().toString());
        BigDecimal finalBalance = accountRepository.findByNumber(accountNumber).orElseThrow().getBalance();
        assertEquals(0, finalBalance.compareTo(new BigDecimal("500.00")), "Withdrawal should succeed when retried with a new idempotency key");
    }

    @Test
    void rejectedWithdrawalIsRecordedInDatabase() throws Exception {
        AccountRepository accountRepository = new AccountRepository();
        CustomerRepository customerRepository = new CustomerRepository();
        BankServiceImpl bankService = new BankServiceImpl();
        String customerId = UUID.randomUUID().toString();
        Customer customer = new Customer(customerId, "Failure Audit Test Customer", "audit" + customerId + "@example.com");
        customerRepository.save(customer);
        String accountNumber = "IT" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        accountRepository.save(new Account(accountNumber, customerId, new BigDecimal("500.00"), "SAVINGS"));
        String idempotencyKey = UUID.randomUUID().toString();

        assertThrows(RuntimeException.class, () -> bankService.withdraw(accountNumber, new BigDecimal("1000.00"), "Failure Audit Test", idempotencyKey));
        BigDecimal finalBalance = accountRepository.findByNumber(accountNumber).orElseThrow().getBalance();
        assertEquals(0, finalBalance.compareTo(new BigDecimal("500.00")), "Rejected withdrawal must not change the balance");
        String transactionId;
        String status;

        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement("SELECT transaction_id, status FROM bank_transaction WHERE idempotency_key = ?")) {
            statement.setString(1, idempotencyKey);
            try (ResultSet resultSet = statement.executeQuery()) {
                assertTrue(resultSet.next(), "Rejected transaction must be stored in bank_transaction");
                transactionId = resultSet.getString("transaction_id");
                status = resultSet.getString("status");
                assertFalse(resultSet.next(), "Only one transaction should be recorded for this idempotency key");
            }
        }

        assertEquals("REJECTED", status);
        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement("SELECT outcome, reason FROM transaction_audit WHERE transaction_id = ?")) {
            statement.setString(1, transactionId);
            try (ResultSet resultSet = statement.executeQuery()) {
                assertTrue(resultSet.next(), "Rejected transaction must have an audit record");
                assertEquals("REJECTED", resultSet.getString("outcome"));
                assertEquals("Insufficient balance", resultSet.getString("reason"));
                assertFalse(resultSet.next(), "Only one audit record should exist for this transaction");
            }
        }
    }

    @Test
    void failedWithdrawalIsRecordedInDatabase() throws Exception {
        AccountRepository accountRepository = new AccountRepository();
        CustomerRepository customerRepository = new CustomerRepository();
        BankServiceImpl bankService = new BankServiceImpl();
        String customerId = UUID.randomUUID().toString();
        customerRepository.save(new Customer(customerId, "Database Failure Test Customer", "dbfailure" + customerId + "@example.com"));
        String accountNumber = "IT" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        accountRepository.save(new Account(accountNumber, customerId, new BigDecimal("1000.00"), "SAVINGS"));
        String idempotencyKey = UUID.randomUUID().toString();
        String functionSql = """
                CREATE OR REPLACE FUNCTION test_force_withdrawal_failure()
                RETURNS TRIGGER AS $$
                BEGIN
                    IF OLD.account_no = '%s' THEN
                        RAISE EXCEPTION 'Simulated database failure for FAILED transaction test';
                    END IF;
                    RETURN NEW;
                END;
                $$ LANGUAGE plpgsql
                """.formatted(accountNumber);

        try (Connection connection = DBConnection.getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute(functionSql);
            statement.execute("""
                    CREATE TRIGGER test_withdrawal_failure_trigger
                    BEFORE UPDATE ON account
                    FOR EACH ROW
                    EXECUTE FUNCTION test_force_withdrawal_failure()
                    """);
        }

        try {
            assertThrows(RuntimeException.class, () -> bankService.withdraw(accountNumber, new BigDecimal("500.00"), "Database Failure Test", idempotencyKey));
            BigDecimal finalBalance = accountRepository.findByNumber(accountNumber).orElseThrow().getBalance();
            assertEquals(0, finalBalance.compareTo(new BigDecimal("1000.00")), "Failed withdrawal must roll back the balance update");
            String transactionId;

            try (Connection connection = DBConnection.getConnection();
                 PreparedStatement statement = connection.prepareStatement("SELECT transaction_id, status FROM bank_transaction WHERE idempotency_key = ?")) {
                statement.setString(1, idempotencyKey);
                try (ResultSet resultSet = statement.executeQuery()) {
                    assertTrue(resultSet.next(), "Failed transaction must be recorded");
                    transactionId = resultSet.getString("transaction_id");
                    assertEquals("FAILED", resultSet.getString("status"));
                    assertFalse(resultSet.next(), "Only one transaction should be recorded");
                }
            }

            try (Connection connection = DBConnection.getConnection();
                 PreparedStatement statement = connection.prepareStatement("SELECT failure_reason FROM failed_transaction WHERE transaction_id = ?")) {
                statement.setString(1, transactionId);
                try (ResultSet resultSet = statement.executeQuery()) {
                    assertTrue(resultSet.next(), "Failed transaction reason must be recorded");
                    assertTrue(resultSet.getString("failure_reason").contains("Simulated database failure"));
                    assertFalse(resultSet.next());
                }
            }

            try (Connection connection = DBConnection.getConnection();
                 PreparedStatement statement = connection.prepareStatement("SELECT outcome, reason FROM transaction_audit WHERE transaction_id = ?")) {
                statement.setString(1, transactionId);
                try (ResultSet resultSet = statement.executeQuery()) {
                    assertTrue(resultSet.next(), "Failed transaction must have an audit record");
                    assertEquals("FAILED", resultSet.getString("outcome"));
                    assertTrue(resultSet.getString("reason").contains("Simulated database failure"));
                    assertFalse(resultSet.next());
                }
            }
        } finally {
            try (Connection connection = DBConnection.getConnection();
                 Statement statement = connection.createStatement()) {
                statement.execute("DROP TRIGGER IF EXISTS test_withdrawal_failure_trigger ON account");
                statement.execute("DROP FUNCTION IF EXISTS test_force_withdrawal_failure()");
            }
        }
    }
}
