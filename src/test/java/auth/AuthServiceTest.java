
package auth;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AuthServiceTest {

    @Test
    void shouldGenerateDifferentHashesForSamePassword() {
        String password = "SecureBank@2026";
        String hash1 = PasswordUtil.hashPassword(password);
        String hash2 = PasswordUtil.hashPassword(password);
        assertNotEquals(hash1, hash2);
    }

    @Test
    void shouldVerifyCorrectPassword() {
        String password = "SecureBank@2026";
        String hash = PasswordUtil.hashPassword(password);
        assertTrue(PasswordUtil.verifyPassword(password, hash));
    }

    @Test
    void shouldRejectIncorrectPassword() {
        String hash = PasswordUtil.hashPassword("SecureBank@2026");
        assertFalse(PasswordUtil.verifyPassword("WrongPassword@2026", hash));
    }

    @Test
    void shouldRejectEmptyPassword() {
        assertThrows(IllegalArgumentException.class,()->PasswordUtil.hashPassword(""));
    }
}
