package com.planova.backend.workspace.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;

@Entity
@Table(name = "workspaces")
public class Workspace {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(name = "created_by", nullable = false, updatable = false)
    private long createdBy;

    @Column(name = "archived_at")
    private Instant archivedAt;

    @Column(name = "created_at", nullable = false, updatable = false, insertable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private long version;

    protected Workspace() {
    }

    public Workspace(String name, long creator) {
        this.name = name;
        this.createdBy = creator;
        touch();
    }

    public long getId() {
        return id;
    }

    public long getCreatedBy() {
        return createdBy;
    }

    public String getName() {
        return name;
    }

    public long getVersion() {
        return version;
    }

    public boolean isArchived() {
        return archivedAt != null;
    }

    public void rename(String value) {
        name = value;
        touch();
    }

    public void setArchived(boolean archived) {
        archivedAt = archived ? Instant.now() : null;
        touch();
    }

    public void touch() {
        Instant now = Instant.now();
        updatedAt = now.equals(updatedAt) ? now.plusNanos(1000) : now;
    }
}
