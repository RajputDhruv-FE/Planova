package com.planova.backend.invitation.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;

public class Preview {
    private final String projectName;
    private final String workspaceName;
    private final String role;
    private final Instant expiresAt;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public String getProjectName() {
        return projectName;
    }

    public Preview(String projectName, String workspaceName, String role, Instant expiresAt) {
        this.projectName = projectName;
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
