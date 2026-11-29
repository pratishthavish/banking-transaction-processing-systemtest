
package auth;

public class UserCredentials {

    private final long userId;
    private final String customerId;
    private final String username;
    private final String passwordHash;
    private final String role;
    private final String status;

    public UserCredentials(long userId,String customerId,String username,String passwordHash,String role,String status) {
        this.userId = userId;
        this.customerId = customerId;
        this.username = username;
        this.passwordHash = passwordHash;
        this.role = role;
        this.status = status;
    }

    public long getUserId() {
        return userId;
    }

    public String getCustomerId() {
        return customerId;
    }

    public String getUsername() {
        return username;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public String getRole() {
        return role;
    }

    public String getStatus() {
        return status;
    }
}
