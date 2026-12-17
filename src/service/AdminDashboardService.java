package service;

import dto.TransactionResponse;
import repository.AdminDashboardRepository;

import java.util.List;

public class AdminDashboardService {
    private final AdminDashboardRepository repository = new AdminDashboardRepository();

    public List<TransactionResponse> getRecentTransactions(int limit) {
        return repository.findRecentTransactions(limit);
    }
}