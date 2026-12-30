package com.planova.backend.project.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "projects")
public class Project {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "workspace_id", updatable = false)
    private long workspaceId;
    @Column(length = 100)
    private String name;
    @Column(length = 2000)
    private String description;
    private LocalDate startDate;
    private LocalDate targetDeadline;
    @Column(updatable = false)
    private long createdBy;
    private Instant archivedAt;
    private long graphVersion;
    @Column(updatable = false)
    private Instant createdAt;
    private Instant updatedAt;
    @Version
    private long version;

    protected Project() {
    }

    public Project(long workspaceId, long actor) {
        this.workspaceId = workspaceId;
        this.createdBy = actor;
        this.createdAt = Instant.now();
    }

    public void edit(String name, String description, LocalDate startDate, LocalDate targetDeadline) {
        this.name = name;
        this.description = description;
        this.startDate = startDate;
        this.targetDeadline = targetDeadline;
        touch();
    }

    public void archive(boolean archived) {
        archivedAt = archived ? Instant.now() : null;
        touch();
    }

    public void touch() {
        Instant now = Instant.now();
        updatedAt = now.equals(updatedAt) ? now.plusNanos(1000) : now;
    }

    public boolean isArchived() {
        return archivedAt != null;
    }

    public Long getId() {
        return id;
    }

    public long getWorkspaceId() {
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

    public long getCreatedBy() {
        return createdBy;
    }

    public long getVersion() {
        return version;
    }

    public long getGraphVersion() {
        return graphVersion;
    }
}
