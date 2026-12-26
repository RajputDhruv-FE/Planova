package com.planova.backend.workspace.entity;

import jakarta.persistence.Embeddable;
import java.io.Serializable;

@Embeddable
public record MembershipId(long workspaceId, long userId) implements Serializable {
}
