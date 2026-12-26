package com.planova.backend.auth.repository;

import java.time.Instant;
import java.util.Optional;

public interface SessionRotation {
    record ConsumedSession(long userId, Instant expiresAt) {
    }

    Optional<ConsumedSession> consume(String digest);
}
