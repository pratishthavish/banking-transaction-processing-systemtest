
package auth;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.concurrent.ConcurrentHashMap;

public class AdminSessionManager {
    private static final long SESSION_DURATION_SECONDS = 30 * 60;
    private static final int TOKEN_BYTES = 32;

    private final SecureRandom secureRandom = new SecureRandom();
    private final ConcurrentHashMap<String, AdminSession> sessions =
            new ConcurrentHashMap<>();

    private record AdminSession(long userId, String username, Instant expiresAt) {}

    public String createSession(UserCredentials user) {
        if (user == null || !"ADMIN".equals(user.getRole())
                || !"ACTIVE".equals(user.getStatus())) {
            throw new IllegalArgumentException("Active admin user is required");
        }

        byte[] tokenBytes = new byte[TOKEN_BYTES];
        secureRandom.nextBytes(tokenBytes);

        String token = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(tokenBytes);

        sessions.put(token, new AdminSession(
                user.getUserId(),
                user.getUsername(),
                Instant.now().plusSeconds(SESSION_DURATION_SECONDS)
        ));

        return token;
    }

    public boolean isValidAdminSession(String token) {
        if (token == null || token.isBlank()) {
            return false;
        }

        AdminSession session = sessions.get(token);
        if (session == null) {
            return false;
        }

        if (Instant.now().isAfter(session.expiresAt())) {
            sessions.remove(token, session);
            return false;
        }

        return true;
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
