package com.planova.backend.auth.security;

/** Only authentication code can construct this subject. Never bind it from a request body. */
public final class VerifiedUser {
    private final long id;

    VerifiedUser(long id) {
        this.id = id;
    }

    public long getId() {
        return id;
    }
}
