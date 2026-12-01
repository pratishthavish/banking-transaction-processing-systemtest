package auth;

import util.DBConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;

public class CustomerPinRepository {
    public boolean hasPin(String accountNumber) throws SQLException {
        String sql = """
                SELECT 1 FROM customer_pin
                WHERE account_no = ?
                """;
        try (Connection connection = DBConnection.getConnection();PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, accountNumber);
            try (ResultSet result = statement.executeQuery()) {
                return result.next();
            }
        }
    }

    public void savePin(String accountNumber, String pinHash) throws SQLException {
        String sql = """
                INSERT INTO customer_pin (account_no, pin_hash)
                VALUES (?, ?)
                """;
        try (Connection connection = DBConnection.getConnection();PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, accountNumber);
            statement.setString(2, pinHash);
            statement.executeUpdate();
        }
    }

    public String getPinHash(String accountNumber) throws SQLException {
        String sql = """
                SELECT pin_hash FROM customer_pin
                WHERE account_no = ?
                """;
        try (Connection connection = DBConnection.getConnection();PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, accountNumber);
            try (ResultSet result = statement.executeQuery()) {
                if (result.next()) {
                    return result.getString("pin_hash");
                }
            }
        }
        return null;
    }

    public boolean isLocked(String accountNumber) throws SQLException {
        String sql = """
                SELECT locked_until FROM customer_pin
                WHERE account_no = ?
                """;
        try (Connection connection = DBConnection.getConnection(); PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, accountNumber);
            try (ResultSet result = statement.executeQuery()) {
                if (result.next()) {
                    Timestamp lockedUntil=result.getTimestamp("locked_until");
                    return lockedUntil != null && lockedUntil.toLocalDateTime().isAfter(LocalDateTime.now());
                }
            }
        }
        return false;
    }

    public void incrementFailedAttempts(String accountNumber)throws SQLException {
        String sql = """
                UPDATE customer_pin
                SET failed_attempts = failed_attempts + 1,
                    locked_until = CASE
                        WHEN failed_attempts + 1 >= 5
                        THEN CURRENT_TIMESTAMP + INTERVAL '15 minutes'
                        ELSE locked_until
                    END,
                    updated_at = CURRENT_TIMESTAMP
                WHERE account_no = ?
                """;
        try (Connection connection = DBConnection.getConnection();PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, accountNumber);
            statement.executeUpdate();
        }
    }
    public void resetFailedAttempts(String accountNumber)
            throws SQLException {
        String sql = """
                UPDATE customer_pin
                SET failed_attempts = 0,
                    locked_until = NULL,
                    updated_at = CURRENT_TIMESTAMP
                WHERE account_no = ?
                """;
        try (Connection connection = DBConnection.getConnection(); PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, accountNumber);
            statement.executeUpdate();
        }
    }
}
