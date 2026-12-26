package com.planova.backend.auth.repository;

import java.util.Optional;

public interface RegistrationInsert {
    Optional<Long> insertIfAbsent(String name, String email, String passwordHash);
}
