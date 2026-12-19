
package service.impl;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import domain.Account;
import domain.Customer;
import domain.Transaction;
import domain.Type;
import exceptions.AccountNotFoundException;
import exceptions.InsufficientFundException;
import exceptions.InsufficientBalanceException;
import exceptions.InvalidTransactionException;
import exceptions.DuplicateTransactionException;
import exceptions.ValidationException;
import repository.AccountRepository;
import repository.CustomerRepository;
import repository.TransactionRepository;
import service.BankService;
import util.DBConnection;
import util.Validation;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;
import repository.FailedTransactionRepository;
import repository.TransactionAuditRepository;
import dto.AccountSummary;
import dto.TransactionResponse;
import dto.FailureReasonSummary;

public class BankServiceImpl implements BankService {
    private static final Logger logger = LoggerFactory.getLogger(BankServiceImpl.class);
    private final AccountRepository accountRepository = new AccountRepository();
    private final TransactionRepository transactionRepository = new TransactionRepository();
    private final CustomerRepository customerRepository = new CustomerRepository();
    private final FailedTransactionRepository failedTransactionRepository = new FailedTransactionRepository();
    private final TransactionAuditRepository transactionAuditRepository = new TransactionAuditRepository();

    private final Validation<String> validateName = name -> {
        if (name == null || name.isBlank()) {
            throw new ValidationException("Name is required");
        }
    };

    private final Validation<String> validateEmail = email -> {
        if (email == null || !email.contains("@")) {
            throw new ValidationException("Valid email is required");
        }
    };

    private final Validation<String> validateType = type -> {
        if (type == null || !(type.equalsIgnoreCase("SAVINGS") || type.equalsIgnoreCase("CURRENT"))) {
            throw new ValidationException("Account Type must be SAVINGS or CURRENT");
        }
    };

    private BigDecimal validateAmount(BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidTransactionException("Amount must be greater than zero");
        }
        try {
            return amount.setScale(2);
        } catch (ArithmeticException e) {
            throw new InvalidTransactionException("Amount cannot have more than 2 decimal places");
        }
    }

    @Override
    public String openAccount(String name, String email, String accountType) {
        validateName.validate(name);
        validateEmail.validate(email);
        validateType.validate(accountType);
        String customerId = UUID.randomUUID().toString();
        Customer customer = new Customer(customerId, name, email);
        customerRepository.save(customer);
        String accountNumber = getAccountNumber();
        Account account = new Account(accountNumber, customerId, BigDecimal.ZERO, accountType.toUpperCase());
        accountRepository.save(account);
        logger.info("New bank account created. Account: {}, Customer: {}", accountNumber, name);
        return accountNumber;
    }

    @Override
    public List<Account> listAccounts() {
        return accountRepository.findAll().stream()
                .sorted(Comparator.comparing(Account::getAccountNo))
                .collect(Collectors.toList());
    }

    @Override
    public List<AccountSummary> getAccountSummaries() {
        return accountRepository.findAllAccountSummaries();
    }

    @Override
    public List<TransactionResponse> getTransactionResponses(String account) {
        return getStatement(account).stream()
                .map(transaction -> new TransactionResponse(
                        transaction.getId(),
                        transaction.getAccountNumber(),
                        transaction.getSourceAccountNumber(),
                        transaction.getDestinationAccountNumber(),
                        transaction.getAmount(),
                        transaction.getTimestamp(),
                        transaction.getNote(),
                        transaction.getType().name(),
                        transaction.getStatus()
                ))
                .toList();
    }

    @Override
    public List<FailureReasonSummary> getFailedTransactionSummary() {
        try (Connection connection = DBConnection.getConnection()) {
            return failedTransactionRepository.findFailureReasonSummary(connection);
        } catch (SQLException e) {
            logger.error("Unable to retrieve failed transaction summary", e);
            throw new RuntimeException("Unable to retrieve failed transaction summary", e);
        }
    }

    @Override
    public void deposit(String accountNumber, BigDecimal amount, String note, String idempotencyKey) {
        String transactionId = UUID.randomUUID().toString();
        long startTime = System.nanoTime();

        logger.info("transactionId={} account={} operation=DEPOSIT result=STARTED amount={}",
                transactionId, accountNumber, amount);

        try {
            BigDecimal value = validateAmount(amount);
            String[] replayedTransactionId = {null};

            executeTransaction(connection -> {
                Transaction existing = checkIdempotency(connection, idempotencyKey, null, accountNumber, value, note, Type.DEPOSIT);
                if (existing != null) {
                    replayedTransactionId[0] = existing.getId();
                    return;
                }

                Account account = getLockedAccount(connection, accountNumber);
                validateActiveAccount(account);
                BigDecimal newBalance = account.getBalance().add(value);
                accountRepository.updateBalance(connection, accountNumber, newBalance);

                Transaction transaction = createTransaction(transactionId, null, accountNumber, value, note, Type.DEPOSIT, idempotencyKey, "SUCCESS");
                transactionRepository.add(connection, transaction);
                transactionAuditRepository.save(connection, transactionId, "SUCCESS", "Deposit completed successfully");
            }, exception -> {
                String message = exception.getMessage() == null ? "" : exception.getMessage();

                if (isIdempotencyError(message)) return;

                String outcome = exception instanceof AccountNotFoundException || exception instanceof ValidationException ? "REJECTED" : "FAILED";

                try {
                    String validAccount = accountRepository.findByNumber(accountNumber).isPresent() ? accountNumber : null;
                    Transaction failedTransaction = createTransaction(transactionId, null, validAccount, value, note, Type.DEPOSIT, idempotencyKey, outcome);
                    recordFailedTransaction(failedTransaction, outcome, message.isBlank() ? "Unknown deposit error" : message);
                } catch (Exception recordingError) {
                    logger.error("Could not prepare deposit failure record. Transaction ID: {}", transactionId, recordingError);
                }
            });

            if (replayedTransactionId[0] != null) {
                logger.info("transactionId={} requestId={} account={} operation=DEPOSIT result=IDEMPOTENT_REPLAY durationMs={}",
                        replayedTransactionId[0], transactionId, accountNumber, getDurationMillis(startTime));
            } else {
                logger.info("transactionId={} account={} operation=DEPOSIT result=SUCCESS durationMs={}",
                        transactionId, accountNumber, getDurationMillis(startTime));
            }
        } catch (RuntimeException e) {
            logTransactionFailure(transactionId, accountNumber, "DEPOSIT", startTime, e);
            throw e;
        }
    }

    @Override
    public void withdraw(String accountNumber, BigDecimal amount, String note, String idempotencyKey) {
        String transactionId = UUID.randomUUID().toString();
        long startTime = System.nanoTime();

        logger.info("transactionId={} account={} operation=WITHDRAW result=STARTED amount={}",
                transactionId, accountNumber, amount);

        try {
            BigDecimal value = validateAmount(amount);
            String[] replayedTransactionId = {null};

            executeTransaction(connection -> {
                Transaction existing = checkIdempotency(connection, idempotencyKey, accountNumber, null, value, note, Type.WITHDRAW);
                if (existing != null) {
                    replayedTransactionId[0] = existing.getId();
                    return;
                }

                Account account = getLockedAccount(connection, accountNumber);
                validateActiveAccount(account);
                BigDecimal currentBalance = account.getBalance();

                if (currentBalance.compareTo(value) < 0) {
                    throw new InsufficientBalanceException("Insufficient balance");
                }

                BigDecimal newBalance = currentBalance.subtract(value);
                accountRepository.updateBalance(connection, accountNumber, newBalance);

                Transaction transaction = createTransaction(transactionId, accountNumber, null, value, note, Type.WITHDRAW, idempotencyKey, "SUCCESS");
                transactionRepository.add(connection, transaction);
                transactionAuditRepository.save(connection, transactionId, "SUCCESS", "Withdrawal completed successfully");
            }, exception -> {
                String message = exception.getMessage() == null ? "" : exception.getMessage();

                if (isIdempotencyError(message)) return;

                String outcome = exception instanceof InsufficientFundException || exception instanceof AccountNotFoundException || exception instanceof ValidationException ? "REJECTED" : "FAILED";

                try {
                    String validAccount = accountRepository.findByNumber(accountNumber).isPresent() ? accountNumber : null;
                    Transaction failedTransaction = createTransaction(transactionId, validAccount, null, value, note, Type.WITHDRAW, idempotencyKey, outcome);
                    recordFailedTransaction(failedTransaction, outcome, message.isBlank() ? "Unknown withdrawal error" : message);
                } catch (Exception recordingError) {
                    logger.error("Could not prepare withdrawal failure record. Transaction ID: {}", transactionId, recordingError);
                }
            });

            if (replayedTransactionId[0] != null) {
                logger.info("transactionId={} requestId={} account={} operation=WITHDRAW result=IDEMPOTENT_REPLAY durationMs={}",
                        replayedTransactionId[0], transactionId, accountNumber, getDurationMillis(startTime));
            } else {
                logger.info("transactionId={} account={} operation=WITHDRAW result=SUCCESS durationMs={}",
                        transactionId, accountNumber, getDurationMillis(startTime));
            }
        } catch (RuntimeException e) {
            logTransactionFailure(transactionId, accountNumber, "WITHDRAW", startTime, e);
            throw e;
        }
    }

    @Override
    public void transfer(String fromAccount, String toAccount, BigDecimal amount, String note, String idempotencyKey) {
        String transactionId = UUID.randomUUID().toString();
        long startTime = System.nanoTime();

        logger.info("transactionId={} sourceAccount={} destinationAccount={} operation=TRANSFER result=STARTED amount={}",
                transactionId, fromAccount, toAccount, amount);

        try {
            if (fromAccount == null || toAccount == null || fromAccount.equals(toAccount)) {
                throw new InvalidTransactionException("Source and destination accounts should not be same.");
            }

            BigDecimal value = validateAmount(amount);
            String[] replayedTransactionId = {null};

            executeTransaction(connection -> {
                Transaction existing = checkIdempotency(connection, idempotencyKey, fromAccount, toAccount, value, note, Type.TRANSFER);
                if (existing != null) {
                    replayedTransactionId[0] = existing.getId();
                    return;
                }

                String firstAccount = fromAccount.compareTo(toAccount) < 0 ? fromAccount : toAccount;
                String secondAccount = fromAccount.compareTo(toAccount) < 0 ? toAccount : fromAccount;

                Account first = getLockedAccount(connection, firstAccount);
                Account second = getLockedAccount(connection, secondAccount);

                Account source = fromAccount.equals(firstAccount) ? first : second;
                Account destination = toAccount.equals(firstAccount) ? first : second;

                validateActiveAccount(source);
                validateActiveAccount(destination);

                BigDecimal sourceBalance = source.getBalance();
                if (sourceBalance.compareTo(value) < 0) {
                    throw new InsufficientBalanceException("Insufficient balance");
                }

                BigDecimal destinationBalance = destination.getBalance();
                accountRepository.updateBalance(connection, fromAccount, sourceBalance.subtract(value));
                accountRepository.updateBalance(connection, toAccount, destinationBalance.add(value));

                Transaction transaction = createTransaction(transactionId, fromAccount, toAccount, value, note, Type.TRANSFER, idempotencyKey, "SUCCESS");
                transactionRepository.add(connection, transaction);
                transactionAuditRepository.save(connection, transactionId, "SUCCESS", "Transfer completed successfully");
            }, exception -> {
                String message = exception.getMessage() == null ? "" : exception.getMessage();

                if (isIdempotencyError(message)) return;

                String outcome = exception instanceof InsufficientFundException || exception instanceof AccountNotFoundException || exception instanceof ValidationException ? "REJECTED" : "FAILED";

                try {
                    String validSource = accountRepository.findByNumber(fromAccount).isPresent() ? fromAccount : null;
                    String validDestination = accountRepository.findByNumber(toAccount).isPresent() ? toAccount : null;
                    Transaction failedTransaction = createTransaction(transactionId, validSource, validDestination, value, note, Type.TRANSFER, idempotencyKey, outcome);
                    recordFailedTransaction(failedTransaction, outcome, message.isBlank() ? "Unknown transfer error" : message);
                } catch (Exception recordingError) {
                    logger.error("Could not prepare transfer failure record. Transaction ID: {}", transactionId, recordingError);
                }
            });

            if (replayedTransactionId[0] != null) {
                logger.info("transactionId={} requestId={} sourceAccount={} destinationAccount={} operation=TRANSFER result=IDEMPOTENT_REPLAY durationMs={}",
                        replayedTransactionId[0], transactionId, fromAccount, toAccount, getDurationMillis(startTime));
            } else {
                logger.info("transactionId={} sourceAccount={} destinationAccount={} operation=TRANSFER result=SUCCESS durationMs={}",
                        transactionId, fromAccount, toAccount, getDurationMillis(startTime));
            }
        } catch (RuntimeException e) {
            logTransactionFailure(transactionId, fromAccount + "->" + toAccount, "TRANSFER", startTime, e);
            throw e;
        }
    }

    @Override
    public List<Transaction> getStatement(String account) {
        return transactionRepository.findByAccount(account);
    }

    @Override
    public List<Account> searchAccountByCustomerName(String query) {
        String search = query == null ? "" : query.toLowerCase();

        return customerRepository.findAll().stream()
                .filter(customer -> customer.getName().toLowerCase().contains(search))
                .flatMap(customer -> accountRepository.findByCustomerId(customer.getId()).stream())
                .sorted(Comparator.comparing(Account::getAccountNo))
                .collect(Collectors.toList());
    }

    private Account getLockedAccount(Connection connection, String accountNumber) throws SQLException {
        Optional<Account> account = accountRepository.findByNumberForUpdate(connection, accountNumber);
        if (account.isEmpty()) {
            logger.warn("Account lookup failed. Account: {}", accountNumber);
            throw new AccountNotFoundException("Account not found: " + accountNumber);
        }
        return account.get();
    }

    private void validateActiveAccount(Account account) {
        if (!"ACTIVE".equalsIgnoreCase(account.getStatus())) {
            throw new InvalidTransactionException("Account is not active");
        }
    }

    private Transaction checkIdempotency(Connection connection, String idempotencyKey, String sourceAccount, String destinationAccount, BigDecimal amount, String note, Type type) throws SQLException {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new InvalidTransactionException("Idempotency key is required");
        }

        transactionRepository.lockIdempotencyKey(connection, idempotencyKey);
        Transaction existing = transactionRepository.findByIdempotencyKey(connection, idempotencyKey);

        if (existing == null) {
            return null;
        }

        boolean sameRequest = existing.getType() == type
                && Objects.equals(existing.getSourceAccountNumber(), sourceAccount)
                && Objects.equals(existing.getDestinationAccountNumber(), destinationAccount)
                && existing.getAmount().compareTo(amount) == 0
                && Objects.equals(existing.getNote(), note);

        if (!sameRequest) {
            throw new DuplicateTransactionException("Idempotency key has already been used for a different request");
        }

        logger.info("Existing transaction found. ID: {}, Status: {}", existing.getId(), existing.getStatus());

        switch (existing.getStatus()) {
            case "SUCCESS":
                logger.info("Returning original successful transaction: {}", existing.getId());
                return existing;
            case "REJECTED":
                throw new InvalidTransactionException("This request was previously rejected. Original transaction ID: " + existing.getId());
            case "FAILED":
                throw new InvalidTransactionException("This request previously failed. Original transaction ID: " + existing.getId());
            default:
                throw new InvalidTransactionException("Unknown transaction status");
        }
    }

    private boolean isIdempotencyError(String message) {
        return message.contains("previously rejected")
                || message.contains("previously failed")
                || message.contains("already been used")
                || message.contains("Idempotency key is required");
    }

    private Transaction createTransaction(String transactionId, String sourceAccount, String destinationAccount, BigDecimal amount, String note, Type type, String idempotencyKey, String status) {
        String accountNumber = sourceAccount != null ? sourceAccount : destinationAccount;
        return new Transaction(transactionId, idempotencyKey, accountNumber, sourceAccount, destinationAccount, amount, LocalDateTime.now(), note, type, status);
    }

    private void executeTransaction(SqlOperation operation, FailureHandler failureHandler) {
        try (Connection connection = DBConnection.getConnection()) {
            connection.setAutoCommit(false);
            try {
                operation.execute(connection);
                connection.commit();
            } catch (Exception e) {
                logger.error("Transaction processing failed. Rolling back changes.", e);
                try {
                    connection.rollback();
                } catch (SQLException rollbackError) {
                    e.addSuppressed(rollbackError);
                    logger.error("Database rollback failed.", rollbackError);
                }
                failureHandler.handle(e);
                throw new RuntimeException("Banking transaction failed: " + e.getMessage(), e);
            }
        } catch (SQLException e) {
            logger.error("Database transaction failed.", e);
            throw new RuntimeException("Database transaction failed", e);
        }
    }

    private void recordFailedTransaction(Transaction transaction, String outcome, String reason) {
        try (Connection connection = DBConnection.getConnection()) {
            connection.setAutoCommit(false);
            try {
                transactionRepository.add(connection, transaction);
                if ("FAILED".equals(outcome)) {
                    failedTransactionRepository.save(connection, transaction.getId(), reason);
                }
                transactionAuditRepository.save(connection, transaction.getId(), outcome, reason);
                connection.commit();
                logger.info("transactionId={} result={} outcomeRecord=RECORDED",
                        transaction.getId(), outcome);
            } catch (Exception e) {
                connection.rollback();
                throw e;
            }
        } catch (Exception e) {
            logger.error("Unable to record transaction outcome. ID: {}", transaction.getId(), e);
        }
    }

    private void logTransactionFailure(String transactionId, String account, String operation, long startTime, Exception exception) {
        String category = getErrorCategory(exception);
        String result = switch (category) {
            case "INSUFFICIENT_FUNDS", "ACCOUNT_NOT_FOUND", "VALIDATION_ERROR",
                 "INVALID_TRANSACTION", "DUPLICATE_TRANSACTION" -> "REJECTED";
            default -> "FAILED";
        };

        logger.error("transactionId={} account={} operation={} result={} errorCategory={} durationMs={} message={}",
                transactionId, account, operation, result, category, getDurationMillis(startTime), exception.getMessage(), exception);
    }

    private String getErrorCategory(Throwable exception) {
        Throwable cause = exception;
        while (cause.getCause() != null && cause.getCause() != cause) {
            cause = cause.getCause();
        }

        if (cause instanceof DuplicateTransactionException) return "DUPLICATE_TRANSACTION";
        if (cause instanceof InsufficientFundException) return "INSUFFICIENT_FUNDS";
        if (cause instanceof AccountNotFoundException) return "ACCOUNT_NOT_FOUND";
        if (cause instanceof InvalidTransactionException) return "INVALID_TRANSACTION";
        if (cause instanceof ValidationException) return "VALIDATION_ERROR";
        if (cause instanceof SQLException) return "DATABASE_ERROR";
        return "INTERNAL_ERROR";
    }

    private long getDurationMillis(long startTime) {
        return (System.nanoTime() - startTime) / 1_000_000;
    }

    @FunctionalInterface
    private interface SqlOperation {
        void execute(Connection connection) throws Exception;
    }

    @FunctionalInterface
    private interface FailureHandler {
        void handle(Exception exception);
    }

    private String getAccountNumber() {
        int size = accountRepository.findAll().size() + 1;
        return String.format("AC%06d", size);
    }
}
