package com.planova.backend.invitation.service;

import com.planova.backend.project.entity.Project;
import com.planova.backend.workspace.entity.Workspace;
import com.planova.backend.invitation.repository.InviteStore;

public record LockedScope(Workspace workspace, Project project, InviteStore<?> store) {
    public InvitationScope scope() {
        return project == null ? new InvitationScope(workspace.getId(), false)
                : new InvitationScope(project.getId(), true);
    }

    public String label() {
        return project == null ? workspace.getName() : project.getName() + " in " + workspace.getName();
    }
}
