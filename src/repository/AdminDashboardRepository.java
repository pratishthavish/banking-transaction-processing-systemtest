
package repository;

import dto.TransactionResponse;
import util.DBConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class AdminDashboardRepository {

    public List<TransactionResponse> findRecentTransactions(int limit) {
        return executeQuery(limit);
    }

    public List<TransactionResponse> findAllTransactions() {
        return executeQuery(0);
    }

    public Map<String, Long> findTransactionSummary() {
        String sql = """
                SELECT
                    COUNT(*) AS total_transactions,
                    COUNT(*) FILTER (WHERE status = 'SUCCESS') AS successful_transactions,
                    COUNT(*) FILTER (WHERE status = 'FAILED') AS failed_transactions,
                    COUNT(*) FILTER (WHERE status = 'REJECTED') AS rejected_transactions
                FROM bank_transaction
                """;

        Map<String, Long> summary = new HashMap<>();

        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {

            if (resultSet.next()) {
                summary.put("totalTransactions", resultSet.getLong("total_transactions"));
                summary.put("successfulTransactions", resultSet.getLong("successful_transactions"));
                summary.put("failedTransactions", resultSet.getLong("failed_transactions"));
                summary.put("rejectedTransactions", resultSet.getLong("rejected_transactions"));
            }

        } catch (SQLException e) {
            throw new RuntimeException("Unable to retrieve transaction summary", e);
        }

        return summary;
    }

    private List<TransactionResponse> executeQuery(int limit) {
        List<TransactionResponse> transactions = new ArrayList<>();

        String sql = """
                SELECT
                    transaction_id,
                    source_account_no,
                    destination_account_no,
                    amount,
                    created_at,
                    description,
                    transaction_type,
                    status,
                    CASE
                        WHEN source_account_no IS NOT NULL
                        THEN source_account_no
                        ELSE destination_account_no
                    END AS account_number
                FROM bank_transaction
                ORDER BY created_at DESC, transaction_id DESC
                """ + (limit > 0 ? " LIMIT ?" : "");

        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            if (limit > 0) {
                statement.setInt(1, Math.max(1, Math.min(limit, 100)));
            }

            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    transactions.add(new TransactionResponse(
                            resultSet.getString("transaction_id"),
                            resultSet.getString("account_number"),
                            resultSet.getString("source_account_no"),
                            resultSet.getString("destination_account_no"),
                            resultSet.getBigDecimal("amount"),
                            resultSet.getTimestamp("created_at").toLocalDateTime(),
                            resultSet.getString("description"),
                            resultSet.getString("transaction_type"),
                            resultSet.getString("status")
                    ));
                }
            }

        } catch (SQLException e) {
            throw new RuntimeException("Unable to retrieve transactions", e);
        }

        return transactions;
    }
}
