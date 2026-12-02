package repository;

import dto.FailureReasonSummary;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class FailedTransactionRepository {
    public void save(Connection connection, String transactionId, String failureReason) throws SQLException {
        String sql = """
                INSERT INTO failed_transaction (
                    transaction_id,
                    failure_reason,
                    created_at
                )
                VALUES (?, ?, CURRENT_TIMESTAMP)
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, transactionId);
            statement.setString(2, failureReason);
            statement.executeUpdate();
        }
    }



    public List<FailureReasonSummary> findFailureReasonSummary(Connection connection) throws SQLException {
        String sql = """
            SELECT reason AS failure_reason, COUNT(*) AS total
            FROM transaction_audit
            WHERE outcome IN ('FAILED', 'REJECTED')
            GROUP BY reason
            ORDER BY total DESC
            """;
        List<FailureReasonSummary> summaries = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                summaries.add(new FailureReasonSummary(
                        resultSet.getString("failure_reason"),
                        resultSet.getLong("total")
                ));
            }
        }
        return summaries;
    }

}
