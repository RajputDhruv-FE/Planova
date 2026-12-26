package com.planova.backend.workspace.entity;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "workspace_members")
public class Membership {
    @EmbeddedId
    private MembershipId id;

    @Column(nullable = false, length = 6)
    private String role;

    @Column(name = "joined_at", insertable = false, updatable = false)
    private Instant joinedAt;

    protected Membership() {
    }

    public Membership(MembershipId id, String role) {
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
