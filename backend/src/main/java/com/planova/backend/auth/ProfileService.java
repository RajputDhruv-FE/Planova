package com.planova.backend.auth;

import com.planova.backend.auth.RegistrationService.Profile;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class ProfileService {
    private final JdbcClient jdbc;
    private final BCryptPasswordEncoder bcrypt = new BCryptPasswordEncoder(12);

    ProfileService(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public Optional<Profile> find(long id) {
        return jdbc.sql("SELECT id::text AS id, name, email, version FROM users WHERE id = ?")
                .param(id).query(Profile.class).optional();
    }

    @Transactional
    public Optional<Profile> rename(long id, String name, long version) {
        return jdbc.sql("""
                UPDATE users SET name = ?, version = version + 1, updated_at = clock_timestamp()
                WHERE id = ? AND version = ?
                RETURNING id::text AS id, name, email, version
                """).params(name, id, version).query(Profile.class).optional();
    }

    @Transactional
    public boolean changePassword(long id, String current, String replacement) {
        var hash = jdbc.sql("SELECT password_hash FROM users WHERE id = ? FOR UPDATE")
                .param(id).query(String.class).optional();
        if (hash.isEmpty() || !bcrypt.matches(current, hash.get())) return false;
        jdbc.sql("""
                UPDATE users SET password_hash = ?, updated_at = clock_timestamp(), version = version + 1
                WHERE id = ?
                """).params(bcrypt.encode(replacement), id).update();
        jdbc.sql("""
                UPDATE refresh_sessions SET revoked_at = clock_timestamp()
                WHERE user_id = ? AND revoked_at IS NULL
                """).param(id).update();
        return true;
    }
}
