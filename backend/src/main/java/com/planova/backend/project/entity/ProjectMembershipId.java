package com.planova.backend.project.entity;

import jakarta.persistence.Embeddable;
import java.io.Serializable;

@Embeddable
public record ProjectMembershipId(long projectId, long userId) implements Serializable {
}
