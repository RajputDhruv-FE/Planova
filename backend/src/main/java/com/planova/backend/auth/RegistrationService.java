package com.planova.backend.auth;

import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class RegistrationService {
    record Profile(String id, String name, String email, long version) {}

    private final JdbcClient jdbc;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(12);

    RegistrationService(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional
    public Optional<Profile> register(String name, String email, String password) {
        return jdbc.sql("""
                INSERT INTO users (name, email, password_hash) VALUES (?, ?, ?)
                ON CONFLICT (email) DO NOTHING
                RETURNING id, name, email, version
                """)
                .params(name, email, encoder.encode(password))
                .query((rs, row) -> new Profile(rs.getString("id"), rs.getString("name"),
                        rs.getString("email"), rs.getLong("version")))
                .optional();
    }
}
