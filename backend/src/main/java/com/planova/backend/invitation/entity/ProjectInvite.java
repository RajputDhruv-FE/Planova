package com.planova.backend.invitation.entity;

import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "project_invites")
@AttributeOverride(name = "scopeId", column = @Column(name = "project_id", updatable = false))
@AttributeOverride(name = "role", column = @Column(length = 7, updatable = false))
public class ProjectInvite extends Invite {
    protected ProjectInvite() {
    }

    public ProjectInvite(long scope, String email, String role, long sender, String digest, Instant now) {
        super(scope, email, role, sender, digest, now);
    }
}
