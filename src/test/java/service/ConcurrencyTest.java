package service;

import domain.Account;
import domain.Customer;
import exceptions.InsufficientFundException;
import org.junit.jupiter.api.Test;
import repository.AccountRepository;
import repository.CustomerRepository;
import service.impl.BankServiceImpl;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import static org.junit.jupiter.api.Assertions.*;

class ConcurrencyTest {
    @Test
    void testMultipleSimultaneousWithdrawals() throws Exception {
        double initialBalance = 10000.0;
        List<Double> withdrawalAmounts = List.of(
                1000.0, 2500.0, 3000.0, 4000.0, 1500.0,
                2000.0, 500.0, 3500.0, 1000.0, 750.0
        );
        AccountRepository accountRepository = new AccountRepository();
        CustomerRepository customerRepository = new CustomerRepository();
        BankServiceImpl bankService = new BankServiceImpl();
        String customerId = UUID.randomUUID().toString();
        Customer customer = new Customer(customerId, "Concurrency Test Customer",
                "test" + customerId + "@example.com");
        customerRepository.save(customer);
        String accountNumber = "CT" + UUID.randomUUID().toString()
                .replace("-", "").substring(0, 12);
        Account account = new Account(accountNumber, customerId, initialBalance, "SAVINGS");
        accountRepository.save(account);

        System.out.println("\nStarting simultaneous withdrawal test...");
        System.out.println("Initial balance: Rs. " + initialBalance);
        System.out.println("Number of withdrawal requests: " + withdrawalAmounts.size());

        ExecutorService executor = Executors.newFixedThreadPool(withdrawalAmounts.size());
        CountDownLatch ready = new CountDownLatch(withdrawalAmounts.size());
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Boolean>> results = new ArrayList<>();

        try {
            for (Double amount : withdrawalAmounts) {
                Future<Boolean> result = executor.submit(() ->
                        makeWithdrawal(bankService, accountNumber, amount, ready, start)
                );
                results.add(result);
            }

            ready.await();
            System.out.println("All users are ready. Processing withdrawals...");
            start.countDown();

            int successfulWithdrawals = 0;
            int failedWithdrawals = 0;
            double totalWithdrawn = 0.0;

            for (int i = 0; i < results.size(); i++) {
                boolean success = results.get(i).get();
                if (success) {
                    successfulWithdrawals++;
                    totalWithdrawn += withdrawalAmounts.get(i);
                } else {
                    failedWithdrawals++;
                }
            }

            BigDecimal finalBalance = accountRepository.findByNumber(accountNumber)
                    .orElseThrow().getBalance();

            System.out.println("\nWithdrawal Results:");
            System.out.println("Successful withdrawals: " + successfulWithdrawals);
            System.out.println("Failed withdrawals: " + failedWithdrawals);
            System.out.println("Total amount withdrawn: Rs. " + totalWithdrawn);
            System.out.println("Final account balance: Rs. " + finalBalance);

            assertEquals(withdrawalAmounts.size(),
                    successfulWithdrawals + failedWithdrawals);
            assertTrue(finalBalance.compareTo(BigDecimal.ZERO) >= 0,
                    "Account balance can never be negative");
            assertEquals(0,
                    BigDecimal.valueOf(initialBalance)
                            .compareTo(BigDecimal.valueOf(totalWithdrawn).add(finalBalance)),
                    "Account balance calculation is incorrect");
            assertTrue(failedWithdrawals > 0,
                    "Some withdrawals should fail due to insufficient funds");

            System.out.println("\nConcurrency test passed!");
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void testSimultaneousWithdrawalsCannotOverdraw() throws Exception {
        double initialBalance = 10000.0;
        AccountRepository accountRepository = new AccountRepository();
        CustomerRepository customerRepository = new CustomerRepository();
        BankServiceImpl bankService = new BankServiceImpl();

        String customerId = UUID.randomUUID().toString();
        Customer customer = new Customer(customerId, "Concurrent Withdrawal Customer",
                "withdrawal" + customerId + "@example.com");
        customerRepository.save(customer);

        String accountNumber = "CT" + UUID.randomUUID().toString()
                .replace("-", "").substring(0, 12);
        Account account = new Account(accountNumber, customerId, initialBalance, "SAVINGS");
        accountRepository.save(account);

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        try {
            Future<Boolean> withdrawal7000 = executor.submit(() ->
                    makeWithdrawal(bankService, accountNumber, 7000.0, ready, start)
            );
            Future<Boolean> withdrawal5000 = executor.submit(() ->
                    makeWithdrawal(bankService, accountNumber, 5000.0, ready, start)
            );

            ready.await();
            start.countDown();

            boolean result7000 = withdrawal7000.get();
            boolean result5000 = withdrawal5000.get();

            BigDecimal finalBalance = accountRepository.findByNumber(accountNumber)
                    .orElseThrow().getBalance();

            int successfulWithdrawals = (result7000 ? 1 : 0)
                    + (result5000 ? 1 : 0);

            System.out.println("\nRs. 10,000 Concurrent Withdrawal Test");
            System.out.println("Rs. 7,000 withdrawal: "
                    + (result7000 ? "SUCCESS" : "FAILED"));
            System.out.println("Rs. 5,000 withdrawal: "
                    + (result5000 ? "SUCCESS" : "FAILED"));
            System.out.println("Final balance: Rs. " + finalBalance);

            assertEquals(1, successfulWithdrawals,
                    "Exactly one withdrawal must succeed");
            assertTrue(finalBalance.compareTo(BigDecimal.ZERO) >= 0,
                    "Account balance must never become negative");

            boolean validBalance =
                    finalBalance.compareTo(new BigDecimal("3000.00")) == 0
                            || finalBalance.compareTo(new BigDecimal("5000.00")) == 0;

            assertTrue(validBalance,
                    "Final balance must be either Rs. 3,000 or Rs. 5,000");

            System.out.println("Concurrent withdrawal test passed!");
        } finally {
            executor.shutdownNow();
        }
    }

    private boolean makeWithdrawal(BankServiceImpl bankService,
                                   String accountNumber,
                                   double amount,
                                   CountDownLatch ready,
                                   CountDownLatch start) throws InterruptedException {
        ready.countDown();
        start.await();

        try {
            bankService.withdraw(accountNumber, amount,
                    "Concurrent Withdrawal", UUID.randomUUID().toString());
            return true;
        } catch (RuntimeException e) {
            if (e.getCause() instanceof InsufficientFundException) {
                return false;
            }
            throw e;
        }
    }
}
