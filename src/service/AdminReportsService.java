
package service;

import repository.AdminReportsRepository;
import java.sql.Timestamp;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class AdminReportsService {

    private static final int DAILY_REPORT_PAGE_SIZE = 100;

    private final AdminReportsRepository repository = new AdminReportsRepository();

    public List<Map<String, Object>> getTopAccounts() {
        return repository.findTopAccounts();
    }

    public List<Map<String, Object>> getFailureReasons() {
        return repository.findFailureReasons();
    }

    public List<Map<String, Object>> getAllFailedTransactions() {
        return repository.findAllFailedTransactions();
    }

    public List<Map<String, Object>> getTransactionsByFailureReason(String reason) {
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("Failure reason is required");
        }
        return repository.findTransactionsByFailureReason(reason.trim());
    }

    public List<Map<String, Object>> getDailyTransactions(
            String type,
            Timestamp beforeTimestamp,
            String beforeId
    ) {
        if (type == null || type.isBlank()) {
            type = "ALL";
        }

        type = type.trim().toUpperCase();

        if (!type.equals("ALL")
                && !type.equals("DEPOSIT")
                && !type.equals("WITHDRAW")
                && !type.equals("TRANSFER")) {
            throw new IllegalArgumentException("Invalid transaction type");
        }

        if ((beforeTimestamp == null) != (beforeId == null)) {
            throw new IllegalArgumentException("Invalid pagination cursor");
        }

        if (beforeId != null) {
            try {
                UUID.fromString(beforeId);
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException("Invalid transaction ID cursor");
            }
        }

        return repository.findDailyTransactions(
                type,
                beforeTimestamp,
                beforeId,
                DAILY_REPORT_PAGE_SIZE
        );
    }

    public List<Map<String, Object>> getAccountsAboveThreshold(int minimum) {
        if (minimum < 0) {
            throw new IllegalArgumentException("Minimum transactions cannot be negative");
        }
        return repository.findAccountsAboveThreshold(minimum);
    }

    public List<Map<String, Object>> getCustomers() {
        return repository.findCustomers();
    }

    public List<Map<String, Object>> getCustomerHistory(String email) {
        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("Customer email is required");
        }
        return repository.findCustomerHistory(email.trim());
    }
}
