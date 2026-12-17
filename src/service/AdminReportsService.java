
package service;

import repository.AdminReportsRepository;
import java.util.List;
import java.util.Map;

public class AdminReportsService {

    private final AdminReportsRepository repository = new AdminReportsRepository();

    public List<Map<String, Object>> getTopAccounts() {
        return repository.findTopAccounts();
    }

    public List<Map<String, Object>> getFailureReasons() {
        return repository.findFailureReasons();
    }

    public List<Map<String, Object>> getDailyTransactions() {
        return repository.findDailyTransactions();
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
