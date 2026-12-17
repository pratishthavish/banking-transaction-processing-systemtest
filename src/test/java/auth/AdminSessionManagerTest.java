
package auth;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AdminSessionManagerTest {
    @Test
    void shouldCreateAndValidateAdminSession() {
        AdminSessionManager manager = new AdminSessionManager();
        UserCredentials admin = new UserCredentials(1, null, "admin", "hash", "ADMIN", "ACTIVE");
        String token = manager.createSession(admin);
        assertNotNull(token);
        assertTrue(manager.isValidAdminSession(token));
    }

    @Test
    void shouldRejectInvalidSession() {
        AdminSessionManager manager = new AdminSessionManager();
        assertFalse(manager.isValidAdminSession(null));
        assertFalse(manager.isValidAdminSession("invalid-token"));
    }

    @Test
    void shouldInvalidateAdminSession() {
        AdminSessionManager manager = new AdminSessionManager();
        UserCredentials admin = new UserCredentials(1, null, "admin", "hash", "ADMIN", "ACTIVE");
        String token = manager.createSession(admin);
        manager.invalidateSession(token);
        assertFalse(manager.isValidAdminSession(token));
    }

    @Test
    void shouldRejectCustomerSessionCreation() {
        AdminSessionManager manager = new AdminSessionManager();
        UserCredentials customer = new UserCredentials(2, "C001", "customer", "hash", "CUSTOMER", "ACTIVE");
        assertThrows(IllegalArgumentException.class, () -> manager.createSession(customer));
    }

    @Test
    void shouldRejectInactiveAdminSessionCreation() {
        AdminSessionManager manager = new AdminSessionManager();
        UserCredentials admin = new UserCredentials(1, null, "admin", "hash", "ADMIN", "INACTIVE");
        assertThrows(IllegalArgumentException.class, () -> manager.createSession(admin));
    }
}
