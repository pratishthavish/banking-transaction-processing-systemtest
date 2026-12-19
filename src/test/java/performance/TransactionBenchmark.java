
package performance;

import domain.Account;
import domain.Customer;
import repository.AccountRepository;
import repository.CustomerRepository;
import service.BankService;
import service.impl.BankServiceImpl;
import util.DBConnection;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;

public class TransactionBenchmark {
    private static final int TRANSACTIONS = 50_000;
    private static final int[] WORKERS = {1, 5, 10, 20};
    private static final BigDecimal AMOUNT = new BigDecimal("1.00");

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
                    customerRepository.save(new Customer(
                            customerId,
                            "Benchmark Customer",
                            "benchmark" + customerId + "@example.com"
                    ));

                    String accountNumber = "BM"
                            + UUID.randomUUID().toString().replace("-", "").substring(0, 12);

                    accountRepository.save(new Account(
                            accountNumber,
                            customerId,
                            BigDecimal.ZERO,
                            "SAVINGS"
                    ));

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
                        final int taskCount = transactionsPerWorker
                                + (w < remainder ? 1 : 0);

                        futures.add(executor.submit(() -> {
                            ready.countDown();
                            start.await();

                            long workerLatency = 0;
                            long workerSuccessful = 0;
                            long workerFailed = 0;

                            for (int i = 0; i < taskCount; i++) {
                                String key = UUID.randomUUID().toString();
                                long operationStart = System.nanoTime();

                                try {
                                    bankService.deposit(
                                            accountNumber,
                                            AMOUNT,
                                            "Performance benchmark",
                                            key
                                    );
                                    workerSuccessful++;
                                } catch (RuntimeException e) {
                                    workerFailed++;
                                } finally {
                                    workerLatency += System.nanoTime() - operationStart;
                                }
                            }

                            return new long[]{
                                    workerLatency,
                                    workerSuccessful,
                                    workerFailed
                            };
                        }));
                    }

                    ready.await();

                    monitor.scheduleAtFixedRate(
                            DBConnection::printPoolStats,
                            0,
                            1,
                            TimeUnit.SECONDS
                    );

                    start.countDown();
                    executor.shutdown();

                    long totalLatency = 0;
                    long successful = 0;
                    long failed = 0;
                    long[] successfulByWorker = new long[workers];

                    for (int i = 0; i < futures.size(); i++) {
                        long[] result = futures.get(i).get();

                        totalLatency += result[0];
                        successfulByWorker[i] = result[1];
                        successful += result[1];
                        failed += result[2];
                    }

                    if (!executor.awaitTermination(1, TimeUnit.MINUTES)) {
                        executor.shutdownNow();
                        throw new IllegalStateException(
                                "Benchmark workers did not terminate"
                        );
                    }

                    long totalAttempts = successful + failed;
                    long totalTime = System.nanoTime() - benchmarkStart;

                    double seconds = totalTime / 1_000_000_000.0;
                    double averageLatencyMs = totalAttempts == 0
                            ? 0
                            : totalLatency / 1_000_000.0 / totalAttempts;

                    double throughput = totalAttempts / seconds;

                    BigDecimal totalBalance = BigDecimal.ZERO;
                    BigDecimal expectedBalance = BigDecimal.ZERO;

                    for (int i = 0; i < accounts.size(); i++) {
                        BigDecimal expectedAccountBalance = AMOUNT.multiply(
                                BigDecimal.valueOf(successfulByWorker[i])
                        );

                        BigDecimal actualBalance = accountRepository
                                .findByNumber(accounts.get(i))
                                .orElseThrow()
                                .getBalance();

                        if (actualBalance.compareTo(expectedAccountBalance) != 0) {
                            throw new IllegalStateException(
                                    "Balance verification failed for account "
                                            + accounts.get(i)
                                            + ". Expected: " + expectedAccountBalance
                                            + ", Actual: " + actualBalance
                            );
                        }

                        totalBalance = totalBalance.add(actualBalance);
                        expectedBalance = expectedBalance.add(expectedAccountBalance);
                    }

                    System.out.printf(
                            "Workers: %d | Attempts: %d | Successful: %d | Failed: %d | "
                                    + "Time: %.2f sec | Average latency: %.3f ms | "
                                    + "Throughput: %.2f tx/sec | Total balance: %s%n",
                            workers,
                            totalAttempts,
                            successful,
                            failed,
                            seconds,
                            averageLatencyMs,
                            throughput,
                            totalBalance.toPlainString()
                    );

                    if (totalAttempts != TRANSACTIONS
                            || successful + failed != TRANSACTIONS
                            || totalBalance.compareTo(expectedBalance) != 0) {
                        throw new IllegalStateException(
                                "Benchmark integrity check failed for "
                                        + workers + " workers"
                        );
                    }

                } finally {
                    monitor.shutdownNow();
                    monitor.awaitTermination(5, TimeUnit.SECONDS);

                    if (!executor.isTerminated()) {
                        executor.shutdownNow();

                        if (!executor.awaitTermination(1, TimeUnit.MINUTES)) {
                            throw new IllegalStateException(
                                    "Benchmark executor did not terminate"
                            );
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
