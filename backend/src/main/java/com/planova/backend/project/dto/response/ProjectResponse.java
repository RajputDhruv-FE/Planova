package com.planova.backend.project.dto.response;

import java.time.LocalDate;

public class ProjectResponse {
    private final String id;
    private final String workspaceId;
    private final String name;
    private final String description;
    private final LocalDate startDate;
    private final LocalDate targetDeadline;
    private final String createdBy;
    private final boolean archived;
    private final boolean workspaceArchived;
    private final String role;
    private final boolean canManage;
    private final long version;
    private final long graphVersion;

    public ProjectResponse(String id,
            String workspaceId,
            String name,
            String description,
            LocalDate startDate,
            LocalDate targetDeadline,
            String createdBy,
            boolean archived,
            boolean workspaceArchived,
            String role,
            boolean canManage,
            long version,
            long graphVersion) {
        this.id = id;
        this.workspaceId = workspaceId;
        this.name = name;
        this.description = description;
        this.startDate = startDate;
        this.targetDeadline = targetDeadline;
        this.createdBy = createdBy;
        this.archived = archived;
        this.workspaceArchived = workspaceArchived;
        this.role = role;
        this.canManage = canManage;
        this.version = version;
        this.graphVersion = graphVersion;
    }

    public String getId() {
        return id;
    }

    public String getWorkspaceId() {
        return workspaceId;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public LocalDate getTargetDeadline() {
        return targetDeadline;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public boolean getArchived() {
        return archived;
    }

    public boolean getWorkspaceArchived() {
        return workspaceArchived;
    }

    public String getRole() {
        return role;
    }

    public boolean getCanManage() {
        return canManage;
    }

    public long getVersion() {
        return version;
    }

    public long getGraphVersion() {
        return graphVersion;
    }
}
