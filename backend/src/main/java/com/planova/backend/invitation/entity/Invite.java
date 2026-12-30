package com.planova.backend.invitation.entity;

import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.Column;
import jakarta.persistence.Id;
import jakarta.persistence.Version;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import java.time.Instant;
import java.time.Duration;

@MappedSuperclass
public abstract class Invite {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(updatable = false)
    private long scopeId;

    @Column(length = 254, updatable = false)
    private String email;

    @Column(length = 7, updatable = false)
    private String role;

    @Column(name = "token_hash", length = 64)
    private String tokenHash;

    @Column(name = "invited_by")
    private long invitedBy;

    @Column(name = "created_at", updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at")
    private Instant updatedAt;

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Column(name = "accepted_at")
    private Instant acceptedAt;

    @Column(name = "accepted_by")
    private Long acceptedBy;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    @Column(length = 8)
    private String status;

    @Column(name = "delivery_status", length = 7)
    private String deliveryStatus;

    @Column(name = "last_attempt_at")
    private Instant lastAttemptAt;

    @Column(name = "attempt_count")
    private int attemptCount;

    @Version
    private long version;

    protected Invite() {
    }

    public Invite(long scopeId, String email, String role, long sender, String digest, Instant now) {
        this.scopeId = scopeId;
        this.email = email;
        this.role = role;
        createdAt = now;
        status = "PENDING";
        rotate(sender, digest, now);
    }

    public void rotate(long sender, String digest, Instant now) {
        tokenHash = digest;
        invitedBy = sender;
        updatedAt = now;
        expiresAt = now.plus(Duration.ofHours(168));
        deliveryStatus = "PENDING";
        lastAttemptAt = now;
        attemptCount++;
    }

    public boolean isPending(Instant now) {
        return "PENDING".equals(status) && expiresAt.isAfter(now);
    }

    public void revoke(Instant now) {
        status = "REVOKED";
        updatedAt = now;
        revokedAt = now;
    }

    public void accept(long actor, Instant now) {
        status = "ACCEPTED";
        acceptedAt = now;
        acceptedBy = actor;
        updatedAt = now;
    }

    public void delivered(boolean sent, Instant now) {
        deliveryStatus = sent ? "SENT" : "FAILED";
        updatedAt = now;
    }

    public long getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public long getInvitedBy() {
        return invitedBy;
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
