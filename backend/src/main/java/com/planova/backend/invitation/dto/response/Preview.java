package com.planova.backend.invitation.dto.response;

import java.time.Instant;

public class Preview {
    private final String workspaceName;
    private final String role;
    private final Instant expiresAt;

    public Preview(String workspaceName, String role, Instant expiresAt) {
        this.workspaceName = workspaceName;
        this.role = role;
        this.expiresAt = expiresAt;
    }

    public String getWorkspaceName() {
        return workspaceName;
    }

    public String getRole() {
        return role;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }
}
