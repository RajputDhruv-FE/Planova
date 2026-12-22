package com.planova.backend.auth.service;

import java.time.Instant;

public interface SessionService {
    record Session(String access, String refresh, Instant expires) {
        @Override
        public String toString() {
            return "Session[redacted]";
        }
    }

    Session login(String email, String password);

    void logout(String raw);

    Session rotate(String raw);
}
