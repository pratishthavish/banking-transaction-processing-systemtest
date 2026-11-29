
package auth;

import java.sql.SQLException;
import java.util.Locale;

public class AuthService {
    private final AuthRepository authRepository;

    public AuthService() {
        this.authRepository = new AuthRepository();
    }

    public void registerUser(String customerId, String username, String password, String role) throws SQLException {
        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("Username is required");
        }
        if (password == null || password.length() < 12) {
            throw new IllegalArgumentException("Password must contain at least 12 characters");
        }
        if (role == null) {
            throw new IllegalArgumentException("Role is required");
        }
        role = role.trim().toUpperCase(Locale.ROOT);
        if (!role.equals("ADMIN") && !role.equals("CUSTOMER")) {
            throw new IllegalArgumentException("Invalid user role");
        }
        if (role.equals("ADMIN") && customerId != null) {
            throw new IllegalArgumentException("Admin cannot be linked to a customer");
        }
        if (role.equals("CUSTOMER")&& (customerId == null || customerId.isBlank())) {
            throw new IllegalArgumentException("Customer ID is required");
        }
        String passwordHash = PasswordUtil.hashPassword(password);
        authRepository.createUser(customerId, username.trim(),passwordHash,role);
    }

    public UserCredentials login(String username, String password) throws SQLException {
        if (username == null || username.isBlank()|| password == null || password.isEmpty()) {
            throw new IllegalArgumentException("Username and password are required");
        }
        UserCredentials user=authRepository.findByUsername(username.trim());
        if (user == null|| !PasswordUtil.verifyPassword(password, user.getPasswordHash())) {
            throw new IllegalArgumentException("Invalid username or password");
        }
        if (!"ACTIVE".equals(user.getStatus())) {
            throw new IllegalArgumentException("Your account is not active");
        }
        return user;
    }
}
