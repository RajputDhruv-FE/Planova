package com.planova.backend.auth.repository;

import java.util.Optional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

public class RegistrationInsertImpl implements RegistrationInsert {
    private final JdbcClient jdbc;

    @Autowired
    public RegistrationInsertImpl(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<Long> insertIfAbsent(String name, String email, String passwordHash) {
        // A concurrent duplicate must return a conflict without aborting the transaction.
        return jdbc.sql("""
                INSERT INTO users (name, email, password_hash) VALUES (?, ?, ?)
                ON CONFLICT (email) DO NOTHING
                RETURNING id
                """).params(name, email, passwordHash).query(Long.class).optional();
    }
}
