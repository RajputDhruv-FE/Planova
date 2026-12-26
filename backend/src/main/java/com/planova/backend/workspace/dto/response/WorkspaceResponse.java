package com.planova.backend.workspace.dto.response;



public class WorkspaceResponse {
    private final String id;
    private final String name;
    private final String createdBy;
    private final String role;
    private final long version;
    private final boolean archived;

    public WorkspaceResponse(String id, String name, String createdBy, String role, long version, boolean archived) {
        this.id = id;
        this.name = name;
        this.createdBy = createdBy;
        this.role = role;
        this.version = version;
        this.archived = archived;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public String getRole() {
        return role;
    }

    public long getVersion() {
        return version;
    }

    public boolean getArchived() {
        return archived;
    }
}
