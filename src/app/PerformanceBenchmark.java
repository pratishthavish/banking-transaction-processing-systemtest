
package app;

import domain.Account;
import domain.Customer;
import repository.AccountRepository;
import repository.CustomerRepository;
import service.impl.BankServiceImpl;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

public class PerformanceBenchmark {
    private static final int TOTAL_TRANSACTIONS = 5000;
    private static final double WITHDRAWAL_AMOUNT = 1.0;

    public static void main(String[] args) throws Exception {
        int[] workerCounts = {1, 5, 10, 20};
        System.out.println("BANKING SYSTEM PERFORMANCE BENCHMARK");
        System.out.println("Transactions per configuration: " + TOTAL_TRANSACTIONS);
        for (int workers : workerCounts) runBenchmark(workers);
    }

    private static void runBenchmark(int workerCount) throws Exception {
        AccountRepository accountRepository = new AccountRepository();
        CustomerRepository customerRepository = new CustomerRepository();
        BankServiceImpl bankService = new BankServiceImpl();

        String customerId = UUID.randomUUID().toString();
        customerRepository.save(new Customer(customerId, "Benchmark Customer",
                "benchmark" + customerId + "@example.com"));

        List<String> accountNumbers = new ArrayList<>();

        for (int i = 0; i < workerCount; i++) {
            int workerTransactions = (TOTAL_TRANSACTIONS + workerCount - 1 - i) / workerCount;
            String accountNumber = "BM" + UUID.randomUUID().toString()
                    .replace("-", "").substring(0, 12);

            accountRepository.save(new Account(accountNumber, customerId,
                    workerTransactions * WITHDRAWAL_AMOUNT, "SAVINGS"));
            accountNumbers.add(accountNumber);
        }

        AtomicInteger successful = new AtomicInteger();
        AtomicLong totalLatency = new AtomicLong();
        ExecutorService executor = Executors.newFixedThreadPool(workerCount);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<?>> futures = new ArrayList<>();

        System.out.println("\nTesting with " + workerCount + " workers...");

        try {
            for (int i = 0; i < workerCount; i++) {
                final int workerIndex = i;
                final String accountNumber = accountNumbers.get(i);

                futures.add(executor.submit(() -> {
                    try {
                        start.await();

                        for (int transactionNumber = workerIndex;
                             transactionNumber < TOTAL_TRANSACTIONS;
                             transactionNumber += workerCount) {

                            long operationStart = System.nanoTime();

                            try {
                                bankService.withdraw(accountNumber, WITHDRAWAL_AMOUNT,
                                        "Benchmark Withdrawal", UUID.randomUUID().toString());
                                successful.incrementAndGet();
                            } finally {
                                totalLatency.addAndGet(System.nanoTime() - operationStart);
                            }
                        }
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        throw new RuntimeException(e);
                    }
                }));
            }

            long startTime = System.nanoTime();
            start.countDown();
            executor.shutdown();

            if (!executor.awaitTermination(30, TimeUnit.MINUTES)) {
                executor.shutdownNow();
                throw new RuntimeException("Benchmark timed out");
            }

            for (Future<?> future : futures) future.get();

            double executionTime = (System.nanoTime() - startTime) / 1_000_000_000.0;
            int completed = successful.get();

            if (completed != TOTAL_TRANSACTIONS) {
                throw new RuntimeException("Transaction count mismatch: " + completed);
            }

            double averageLatency = totalLatency.get() / 1_000_000.0 / completed;
            double throughput = completed / executionTime;
            double totalFinalBalance = 0;

            for (String accountNumber : accountNumbers) {
                double balance = accountRepository.findByNumber(accountNumber)
                        .orElseThrow().getBalance();

                if (Math.abs(balance) > 0.01) {
                    throw new RuntimeException("Account balance verification failed: "
                            + accountNumber + ", balance: " + balance);
                }

                totalFinalBalance += balance;
            }

            System.out.println("Successful transactions: " + completed);
            System.out.println("Failed transactions: 0");
            System.out.println("Final combined balance: Rs. " + totalFinalBalance);
            System.out.printf("Execution time: %.2f seconds%n", executionTime);
            System.out.printf("Average latency: %.3f ms%n", averageLatency);
            System.out.printf("Throughput: %.2f transactions/sec%n", throughput);

        } finally {
            if (!executor.isTerminated()) executor.shutdownNow();
        }
    }
}
