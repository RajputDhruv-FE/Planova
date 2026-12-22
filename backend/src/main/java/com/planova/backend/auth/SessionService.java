package com.planova.backend.auth;

import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class SessionService {
    record Session(String access, String refresh, Instant expires) {
        @Override public String toString() { return "Session[redacted]"; }
    }
    private record Account(long id, String hash) {
        @Override public String toString() { return "Account[redacted]"; }
    }
    private final JdbcClient jdbc;
    private final AccessTokens tokens;
    private final SecureRandom random = new SecureRandom();
    private final BCryptPasswordEncoder bcrypt = new BCryptPasswordEncoder(12);
    private final String dummyHash = bcrypt.encode(UUID.randomUUID().toString());

    SessionService(JdbcClient jdbc, AccessTokens tokens) {
        this.jdbc = jdbc;
        this.tokens = tokens;
    }

    @Transactional
    public Optional<Session> login(String email, String password) {
        var account = jdbc.sql("SELECT id, password_hash FROM users WHERE email = ? FOR SHARE")
                .param(email).query((rs, row) -> new Account(rs.getLong(1), rs.getString(2))).optional();
        // Keep the BCrypt work even when the email is unknown.
        if (!bcrypt.matches(password, account.map(Account::hash).orElse(dummyHash))) return Optional.empty();
        return account.map(user -> issue(user.id(), Instant.now().plus(Duration.ofDays(7))));
    }

    @Transactional
    public void logout(String raw) {
        if (raw == null || !raw.matches("[A-Za-z0-9_-]{43}")) return;
        jdbc.sql("UPDATE refresh_sessions SET revoked_at = clock_timestamp() WHERE token_hash = ? AND revoked_at IS NULL")
                .param(hash(raw)).update();
    }

    @Transactional
    public Optional<Session> rotate(String raw) {
        if (raw == null || !raw.matches("[A-Za-z0-9_-]{43}")) return Optional.empty();
        // Login and rotation lock the user before issuing sessions. Password change
        // takes the exclusive lock first so revocation sees all earlier issuances.
        String digest = hash(raw);
        if (jdbc.sql("""
                SELECT u.id FROM users u JOIN refresh_sessions s ON s.user_id = u.id
                WHERE s.token_hash = ? AND s.revoked_at IS NULL FOR SHARE OF u
                """).param(digest).query(Long.class).optional().isEmpty()) return Optional.empty();
        // A competing update rechecks revoked_at after waiting for the row lock.
        return jdbc.sql("""
                UPDATE refresh_sessions SET revoked_at = clock_timestamp()
                WHERE token_hash = ? AND revoked_at IS NULL AND expires_at > clock_timestamp()
                RETURNING user_id, expires_at
                """).param(digest)
                .query((rs, row) -> Map.entry(rs.getLong(1), rs.getTimestamp(2).toInstant()))
                .optional().map(old -> issue(old.getKey(), old.getValue()));
    }

    private Session issue(long user, Instant expires) {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String refresh = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        jdbc.sql("INSERT INTO refresh_sessions(user_id, token_hash, expires_at) VALUES (?, ?, ?)")
                .params(user, hash(refresh), expires.atOffset(ZoneOffset.UTC)).update();
        return new Session(tokens.issue(user), refresh, expires);
    }

    static String hash(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.US_ASCII)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
