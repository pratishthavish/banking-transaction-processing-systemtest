package repository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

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
}
