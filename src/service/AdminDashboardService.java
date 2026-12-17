
package service;

import dto.TransactionResponse;
import repository.AdminDashboardRepository;

import java.util.List;
import java.util.Map;

public class AdminDashboardService {
    private final AdminDashboardRepository repository = new AdminDashboardRepository();

    public List<TransactionResponse> getRecentTransactions(int limit) {
        return repository.findRecentTransactions(limit);
    }

    public List<TransactionResponse> getAllTransactions() {
        return repository.findAllTransactions();
    }

    public Map<String, Long> getTransactionSummary() {
        return repository.findTransactionSummary();
    }
}
