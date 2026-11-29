
package auth;

import util.DBConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class AuthRepository {
    public void createUser(
            String customerId,
            String username,
            String passwordHash,
            String role) throws SQLException {
        String sql = """
                INSERT INTO user_credentials
                (customer_id, username, password_hash, role)
                VALUES (?, ?, ?, ?)
                """;
        try (Connection connection = DBConnection.getConnection(); PreparedStatement statement = connection.prepareStatement(sql)) {

            if (customerId == null) {
                statement.setNull(1, java.sql.Types.VARCHAR);
            } else {
                statement.setString(1, customerId);
            }

            statement.setString(2, username);
            statement.setString(3, passwordHash);
            statement.setString(4, role);

            statement.executeUpdate();
        }
    }

    public UserCredentials findByUsername(String username) throws SQLException {
        String sql = """
                SELECT user_id, customer_id, username,
                       password_hash, role, status
                FROM user_credentials
                WHERE username = ?
                """;
        try (Connection connection = DBConnection.getConnection(); PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, username);
            try (ResultSet result = statement.executeQuery()) {
                if (result.next()) {
                    return new UserCredentials(
                            result.getLong("user_id"),
                            result.getString("customer_id"),
                            result.getString("username"),
                            result.getString("password_hash"),
                            result.getString("role"),
                            result.getString("status")
                    );
                }
            }
        }
        return null;
    }
}
