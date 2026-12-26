package com.planova.backend.auth.security;

import com.planova.backend.auth.entity.IdentityProvider;

// Constructible only by the provider verification layer.
public final class VerifiedIdentity {
    private final IdentityProvider provider;
    private final String subject;
    private final String email;
    private final String name;
    private final boolean eligible;

    VerifiedIdentity(IdentityProvider provider, String subject, String email, String name, boolean eligible) {
        this.provider = provider;
        this.subject = subject;
        this.email = email;
        this.name = name;
        this.eligible = eligible;
    }

    public IdentityProvider getProvider() {
        return provider;
    }

    public String getSubject() {
        return subject;
    }

    public String getEmail() {
        return email;
    }

    public String getName() {
        return name;
    }

    public boolean isEligible() {
        return eligible;
    }
}
