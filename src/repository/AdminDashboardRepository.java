
package repository;

import dto.TransactionResponse;
import util.DBConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class AdminDashboardRepository {

    public List<TransactionResponse> findRecentTransactions(int limit) {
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
                LIMIT ?
                """;

        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setInt(1, Math.max(1, Math.min(limit, 50)));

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
            throw new RuntimeException("Unable to retrieve recent transactions", e);
        }

        return transactions;
    }
}
