
package auth;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.concurrent.ConcurrentHashMap;

public class CustomerSessionManager {
    private static final long SESSION_DURATION_SECONDS = 30 * 60;
    private static final int TOKEN_BYTES = 32;

    private final SecureRandom secureRandom = new SecureRandom();
    private final ConcurrentHashMap<String, CustomerSession> sessions =
            new ConcurrentHashMap<>();

    private record CustomerSession(String accountNumber, Instant expiresAt) {}

    public String createSession(String accountNumber) {
        byte[] tokenBytes = new byte[TOKEN_BYTES];
        secureRandom.nextBytes(tokenBytes);

        String token = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(tokenBytes);

        sessions.put(token, new CustomerSession(
                accountNumber,
                Instant.now().plusSeconds(SESSION_DURATION_SECONDS)
        ));

        return token;
    }

    public String getAccountNumber(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }

        CustomerSession session = sessions.get(token);

        if (session == null) {
            return null;
        }

        if (Instant.now().isAfter(session.expiresAt())) {
            sessions.remove(token, session);
            return null;
        }

        return session.accountNumber();
    }

    public void invalidateSession(String token) {
        if (token != null && !token.isBlank()) {
            sessions.remove(token);
        }
    }

    public long getSessionDurationSeconds() {
        return SESSION_DURATION_SECONDS;
    }
}
