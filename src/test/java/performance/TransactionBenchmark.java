
package performance;

import domain.Account;
import domain.Customer;
import repository.AccountRepository;
import repository.CustomerRepository;
import service.BankService;
import service.impl.BankServiceImpl;
import util.DBConnection;
import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.*;

public class TransactionBenchmark {
    private static final int TRANSACTIONS = 50_000;
    private static final int[] WORKERS = {1, 5, 10, 20};
    private static final double AMOUNT = 1.00;

    public static void main(String[] args) throws Exception {
        ch.qos.logback.classic.Logger bankLogger =
                (ch.qos.logback.classic.Logger) org.slf4j.LoggerFactory.getLogger(BankServiceImpl.class);
        bankLogger.setLevel(ch.qos.logback.classic.Level.WARN);

        try {
            BankService bankService = new BankServiceImpl();
            AccountRepository accountRepository = new AccountRepository();
            CustomerRepository customerRepository = new CustomerRepository();

            System.out.println("TRANSACTION PERFORMANCE BENCHMARK");
            System.out.println("Transactions per configuration: " + TRANSACTIONS);

            for (int workers : WORKERS) {
                List<String> accounts = new ArrayList<>();

                for (int w = 0; w < workers; w++) {
                    String customerId = UUID.randomUUID().toString();
                    customerRepository.save(new Customer(customerId, "Benchmark Customer",
                            "benchmark" + customerId + "@example.com"));

                    String accountNumber = "BM" + UUID.randomUUID().toString()
                            .replace("-", "").substring(0, 12);

                    accountRepository.save(new Account(accountNumber, customerId, 0.0, "SAVINGS"));
                    accounts.add(accountNumber);
                }

                ExecutorService executor = Executors.newFixedThreadPool(workers);
                ScheduledExecutorService monitor = Executors.newSingleThreadScheduledExecutor();
                CountDownLatch ready = new CountDownLatch(workers);
                CountDownLatch start = new CountDownLatch(1);
                List<Future<long[]>> futures = new ArrayList<>();

                int transactionsPerWorker = TRANSACTIONS / workers;
                int remainder = TRANSACTIONS % workers;

                System.out.println("\nRunning with " + workers + " workers...");
                long benchmarkStart = System.nanoTime();

                try {
                    for (int w = 0; w < workers; w++) {
                        final String accountNumber = accounts.get(w);
                        final int taskCount = transactionsPerWorker + (w < remainder ? 1 : 0);

                        futures.add(executor.submit(() -> {
                            ready.countDown();
                            start.await();

                            long workerLatency = 0;
                            long workerCompleted = 0;

                            for (int i = 0; i < taskCount; i++) {
                                String key = UUID.randomUUID().toString();
                                long operationStart = System.nanoTime();

                                bankService.deposit(accountNumber, AMOUNT,
                                        "Performance benchmark", key);

                                workerLatency += System.nanoTime() - operationStart;
                                workerCompleted++;
                            }

                            return new long[]{workerLatency, workerCompleted};
                        }));
                    }

                    ready.await();
                    monitor.scheduleAtFixedRate(DBConnection::printPoolStats,
                            0, 1, TimeUnit.SECONDS);
                    start.countDown();
                    executor.shutdown();

                    long totalLatency = 0;
                    long completed = 0;

                    for (Future<long[]> future : futures) {
                        long[] result = future.get();
                        totalLatency += result[0];
                        completed += result[1];
                    }

                    if (!executor.awaitTermination(1, TimeUnit.MINUTES)) {
                        executor.shutdownNow();
                        throw new IllegalStateException("Benchmark workers did not terminate");
                    }

                    long totalTime = System.nanoTime() - benchmarkStart;
                    double seconds = totalTime / 1_000_000_000.0;
                    double averageLatencyMs = totalLatency / 1_000_000.0 / completed;
                    double throughput = completed / seconds;

                    BigDecimal totalBalance = BigDecimal.ZERO;
                    BigDecimal expectedBalance = BigDecimal.ZERO;

                    for (int i = 0; i < accounts.size(); i++) {
                        int expectedTransactions = transactionsPerWorker
                                + (i < remainder ? 1 : 0);

                        BigDecimal expectedAccountBalance =
                                BigDecimal.valueOf(AMOUNT)
                                        .multiply(BigDecimal.valueOf(expectedTransactions));

                        BigDecimal actualBalance = accountRepository
                                .findByNumber(accounts.get(i))
                                .orElseThrow().getBalance();

                        if (actualBalance.compareTo(expectedAccountBalance) != 0) {
                            throw new IllegalStateException(
                                    "Balance verification failed for account "
                                            + accounts.get(i)
                                            + ". Expected: " + expectedAccountBalance
                                            + ", Actual: " + actualBalance);
                        }

                        totalBalance = totalBalance.add(actualBalance);
                        expectedBalance = expectedBalance.add(expectedAccountBalance);
                    }

                    System.out.printf(
                            "Workers: %d | Completed: %d | Time: %.2f sec | Average latency: %.3f ms | Throughput: %.2f tx/sec | Total balance: %s%n",
                            workers, completed, seconds, averageLatencyMs,
                            throughput, totalBalance.toPlainString()
                    );

                    if (completed != TRANSACTIONS
                            || totalBalance.compareTo(expectedBalance) != 0) {
                        throw new IllegalStateException(
                                "Benchmark integrity check failed for " + workers + " workers");
                    }

                } finally {
                    monitor.shutdownNow();
                    monitor.awaitTermination(5, TimeUnit.SECONDS);

                    if (!executor.isTerminated()) {
                        executor.shutdownNow();

                        if (!executor.awaitTermination(1, TimeUnit.MINUTES)) {
                            throw new IllegalStateException(
                                    "Benchmark executor did not terminate");
                        }
                    }
                }
            }

            System.out.println("\nAll benchmark runs completed successfully.");

        } finally {
            DBConnection.closePool();
        }
    }
}
