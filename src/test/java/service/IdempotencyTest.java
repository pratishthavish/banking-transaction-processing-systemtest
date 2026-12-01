package service;

import domain.Account;
import domain.Customer;
import org.junit.jupiter.api.Test;
import repository.AccountRepository;
import repository.CustomerRepository;
import service.impl.BankServiceImpl;

import java.util.UUID;
import java.util.ArrayList;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
class IdempotencyTest {

    @Test
    void NoduplicateDeposit() {
        AccountRepository accountRepository = new AccountRepository();
        CustomerRepository customerRepository = new CustomerRepository();
        BankServiceImpl bankService = new BankServiceImpl();

        String customerId = UUID.randomUUID().toString();

        Customer customer = new Customer(customerId,"Idempotency Test Customer","idempotency" + customerId + "@example.com");
        customerRepository.save(customer);
        String accountNumber = "IT"+UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        Account account = new Account(accountNumber,customerId,1000.0,"SAVINGS");
        accountRepository.save(account);

        String idempotencyKey = UUID.randomUUID().toString();
        bankService.deposit(accountNumber,500.0,"Idempotency Test Deposit",idempotencyKey);
        bankService.deposit(accountNumber,500.0,"Idempotency Test Deposit",idempotencyKey);
        double finalBalance = accountRepository.findByNumber(accountNumber).orElseThrow().getBalance();
        assertEquals(1500.0, finalBalance, 0.01, "Duplicate deposit should not increase the balance twice");
    }

    @Test
    void rejectSameIdempotencyKeyWithDifferentAmount() {

        AccountRepository accountRepository = new AccountRepository();
        CustomerRepository customerRepository = new CustomerRepository();
        BankServiceImpl bankService = new BankServiceImpl();

        String customerId = UUID.randomUUID().toString();
        Customer customer = new Customer(customerId,"Idempotency Test Customer","idempotency" + customerId + "@example.com");
        customerRepository.save(customer);

        String accountNumber = "IT"+UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        Account account = new Account(accountNumber,customerId,1000.0,"SAVINGS");
        accountRepository.save(account);

        String idempotencyKey = UUID.randomUUID().toString();
        bankService.deposit(accountNumber,500.0,"Idempotency Test Deposit",idempotencyKey);
        assertThrows(RuntimeException.class,() -> bankService.deposit(accountNumber,700.0,"Idempotency Test Deposit",idempotencyKey));
        double finalBalance = accountRepository.findByNumber(accountNumber).orElseThrow().getBalance();
        assertEquals(1500.0, finalBalance,0.01,"A different request using the same key must not change the balance");
    }

    @Test
    void concurrentDuplicateDeposits() throws Exception {
        AccountRepository accountRepository = new AccountRepository();
        CustomerRepository customerRepository = new CustomerRepository();
        BankServiceImpl bankService = new BankServiceImpl();
        String customerId = UUID.randomUUID().toString();
        Customer customer = new Customer(customerId,"Concurrent Idempotency Customer","concurrent" + customerId + "@example.com");
        customerRepository.save(customer);
        String accountNumber = "IT"+UUID.randomUUID().toString().replace("-", "").substring(0, 12);

        Account account = new Account(accountNumber,customerId,1000.0,"SAVINGS");
        accountRepository.save(account);
        String idempotencyKey = UUID.randomUUID().toString();
        int requestCount = 10;
        ExecutorService executor =Executors.newFixedThreadPool(requestCount);
        CountDownLatch ready = new CountDownLatch(requestCount);
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<?>> results = new ArrayList<>();
            for (int i = 0; i < requestCount; i++) {
                Future<?> result = executor.submit(() -> {
                    ready.countDown();
                    try {
                        start.await();
                        bankService.deposit(accountNumber,500.0,"Concurrent Idempotency Deposit",idempotencyKey);

                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        throw new RuntimeException(e);
                    }
                });
                results.add(result);
            }
            ready.await();
            start.countDown();
            for (Future<?> result : results) {
                result.get();
            }
            double finalBalance = accountRepository.findByNumber(accountNumber).orElseThrow().getBalance();
            assertEquals(1500.0,finalBalance,0.01,"Concurrent duplicate deposits should be processed only once");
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
        Account account = new Account(accountNumber, customerId, 500.0, "SAVINGS");
        accountRepository.save(account);

        String originalKey = UUID.randomUUID().toString();
        assertThrows(RuntimeException.class, () -> bankService.withdraw(accountNumber, 1000.0, "Retry Test Withdrawal", originalKey));
        assertThrows(RuntimeException.class, () -> bankService.withdraw(accountNumber, 1000.0, "Retry Test Withdrawal", originalKey));

        bankService.deposit(accountNumber, 1000.0, "Adding funds", UUID.randomUUID().toString());
        bankService.withdraw(accountNumber, 1000.0, "Retry Test Withdrawal", UUID.randomUUID().toString());
        double finalBalance = accountRepository.findByNumber(accountNumber).orElseThrow().getBalance();
        assertEquals(500.0, finalBalance, 0.01, "Withdrawal should succeed when retried with a new idempotency key");
    }

}
