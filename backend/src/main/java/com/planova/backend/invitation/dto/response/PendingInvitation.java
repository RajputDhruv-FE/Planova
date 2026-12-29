package com.planova.backend.invitation.dto.response;

import java.time.Instant;

public class PendingInvitation {
    private final String id;
    private final String email;
    private final String role;
    private final Instant expiresAt;
    private final String deliveryStatus;
    private final long version;

    public PendingInvitation(String id, String email, String role, Instant expiresAt, String deliveryStatus, long version) {
        this.id = id;
        this.email = email;
        this.role = role;
        this.expiresAt = expiresAt;
        this.deliveryStatus = deliveryStatus;
        this.version = version;
    }

    public String getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public String getRole() {
        return role;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public String getDeliveryStatus() {
        return deliveryStatus;
    }

    public long getVersion() {
        return version;
    }
}
