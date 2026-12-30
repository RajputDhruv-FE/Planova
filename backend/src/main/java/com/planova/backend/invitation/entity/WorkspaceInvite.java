package com.planova.backend.invitation.entity;

import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "workspace_invites")
@AttributeOverride(name = "scopeId", column = @Column(name = "workspace_id", updatable = false))
@AttributeOverride(name = "role", column = @Column(length = 6, updatable = false))
public class WorkspaceInvite extends Invite {
    protected WorkspaceInvite() {
    }

    public WorkspaceInvite(long scope, String email, String role, long sender, String digest, Instant now) {
        super(scope, email, role, sender, digest, now);
    }
}
