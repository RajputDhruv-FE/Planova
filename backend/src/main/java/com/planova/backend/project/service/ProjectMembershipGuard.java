package com.planova.backend.project.service;

import com.planova.backend.project.entity.Project;
import com.planova.backend.project.entity.ProjectMembership;
import com.planova.backend.project.entity.ProjectMembershipId;
import com.planova.backend.project.repository.ProjectMemberRepository;
import com.planova.backend.project.repository.ProjectRepository;
import com.planova.backend.workspace.exception.WorkspaceException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Component
@Transactional(propagation = Propagation.MANDATORY)
public class ProjectMembershipGuard {
    private final ProjectRepository projects;
    private final ProjectMemberRepository members;

    @Autowired
    public ProjectMembershipGuard(ProjectRepository projects, ProjectMemberRepository members) {
        this.projects = projects;
        this.members = members;
    }

    public void requireReplacement(long project, ProjectMembership member) {
        if ("MANAGER".equals(member.getRole()) && members.countByIdProjectIdAndRole(project, "MANAGER") <= 1) {
            throw new WorkspaceException(409, "LAST_PROJECT_MANAGER", "Appoint another project manager first.");
        }
    }

    public void workspaceChange(long workspace, long target, long actor, boolean removed) {
        if (removed) {
            for (Project project : projects.lockJoined(workspace, target)) {
                ProjectMembership member = members.findById(new ProjectMembershipId(project.getId(), target))
                        .orElseThrow();
                requireReplacement(project.getId(), member);
                members.delete(member);
                project.touch();
            }
        }
        members.revoke(workspace, 0, target, actor, removed);
    }
}
