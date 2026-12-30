package com.planova.backend.invitation.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
public class Accepted {
    private final String projectId;
    private final String workspaceId;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public String getProjectId() {
        return projectId;
    }

    public Accepted(String projectId, String workspaceId) {
        this.projectId = projectId;
        this.workspaceId = workspaceId;
    }

    public String getWorkspaceId() {
        return workspaceId;
    }
}
