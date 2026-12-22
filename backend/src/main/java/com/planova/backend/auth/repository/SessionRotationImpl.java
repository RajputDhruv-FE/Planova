package com.planova.backend.auth.repository;

import java.util.Optional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

public class SessionRotationImpl implements SessionRotation {
    private final JdbcClient jdbc;

    @Autowired
    public SessionRotationImpl(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<ConsumedSession> consume(String digest) {
        // Lock the user before the session, matching password change's lock order.
        Optional<Long> owner = jdbc.sql("""
                SELECT u.id FROM users u JOIN refresh_sessions s ON s.user_id = u.id
                WHERE s.token_hash = ? AND s.revoked_at IS NULL FOR SHARE OF u
                """).param(digest).query(Long.class).optional();
        if (owner.isEmpty()) {
            return Optional.empty();
        }
        // PostgreSQL rechecks revoked_at after a concurrent row update.
        return jdbc.sql("""
                UPDATE refresh_sessions SET revoked_at = clock_timestamp()
                WHERE token_hash = ? AND revoked_at IS NULL AND expires_at > clock_timestamp()
                RETURNING user_id, expires_at
                """).param(digest)
                .query((rs, row) -> new ConsumedSession(rs.getLong(1), rs.getTimestamp(2).toInstant()))
                .optional();
    }
}
