package repository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

public class TransactionAuditRepository {

    public void save(
            Connection connection,String transactionId,String outcome, String reason) throws SQLException {
        String sql = """
                INSERT INTO transaction_audit (
                    transaction_id,
                    outcome,
                    reason,
                    created_at
                )
                VALUES (?, ?, ?, CURRENT_TIMESTAMP)
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, transactionId);
            statement.setString(2, outcome);
            statement.setString(3, reason);
            statement.executeUpdate();
        }
    }
}
