package com.planova.backend.invitation.dto.response;



public class Accepted {
    private final String workspaceId;

    public Accepted(String workspaceId) {
        this.workspaceId = workspaceId;
    }

    public String getWorkspaceId() {
        return workspaceId;
    }
}
