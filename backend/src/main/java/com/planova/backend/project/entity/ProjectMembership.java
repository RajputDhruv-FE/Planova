package com.planova.backend.project.entity;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "project_members")
public class ProjectMembership {
    @EmbeddedId
    private ProjectMembershipId id;

    @Column(nullable = false, length = 7)
    private String role;

    @Column(name = "joined_at", insertable = false, updatable = false)
    private Instant joinedAt;

    protected ProjectMembership() {
    }

    public ProjectMembership(ProjectMembershipId id, String role) {
        this.id = id;
        this.role = role;
    }

    public String getRole() {
        return role;
    }

    public void changeRole(String role) {
        this.role = role;
    }
}
