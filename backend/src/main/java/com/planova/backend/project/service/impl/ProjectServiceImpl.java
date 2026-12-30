package com.planova.backend.project.service.impl;

import com.planova.backend.auth.security.VerifiedUser;
import com.planova.backend.project.dto.request.ProjectInput;
import com.planova.backend.project.dto.response.ProjectResponse;
import com.planova.backend.project.entity.Project;
import com.planova.backend.project.entity.ProjectMembership;
import com.planova.backend.project.entity.ProjectMembershipId;
import com.planova.backend.project.repository.ProjectMemberRepository;
import com.planova.backend.project.repository.ProjectRepository;
import com.planova.backend.project.repository.ProjectView;
import com.planova.backend.project.service.ProjectFields;
import com.planova.backend.project.service.ProjectMembershipGuard;
import com.planova.backend.project.service.ProjectService;
import com.planova.backend.workspace.dto.response.MemberResponse;
import com.planova.backend.workspace.dto.response.PageResponse;
import com.planova.backend.workspace.entity.MembershipId;
import com.planova.backend.workspace.entity.Workspace;
import com.planova.backend.workspace.exception.WorkspaceException;
import com.planova.backend.workspace.repository.MemberView;
import com.planova.backend.workspace.repository.MembershipRepository;
import com.planova.backend.workspace.repository.WorkspaceRepository;
import com.planova.backend.workspace.repository.WorkspaceView;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import static com.planova.backend.project.service.ProjectFields.invalid;

@Service
@Transactional
public class ProjectServiceImpl implements ProjectService {
    private final ProjectRepository projects;
    private final ProjectMemberRepository members;
    private final WorkspaceRepository workspaces;
    private final MembershipRepository memberships;
    private final ProjectMembershipGuard guard;

    @Autowired
    public ProjectServiceImpl(ProjectRepository projects, ProjectMemberRepository members,
            WorkspaceRepository workspaces, MembershipRepository memberships, ProjectMembershipGuard guard) {
        this.projects = projects;
        this.members = members;
        this.workspaces = workspaces;
        this.memberships = memberships;
        this.guard = guard;
    }

    @Override
    public PageResponse<ProjectResponse> list(VerifiedUser actor, long workspace, String search,
            boolean archived, int page, int size) {
        WorkspaceView parent = access(workspace, actor.getId(), false);
        if (search.indexOf(0) >= 0 || search.codePointCount(0, search.length()) > 100) {
            throw invalid("Check the project search text.");
        }
        Page<ProjectView> rows = projects.visible(workspace, actor.getId(), admin(parent), archived,
                search.strip(), pagination(page, size));
        return new PageResponse<>(rows.map(row -> response(parent, row.project(), row.role())).getContent(),
                page, size, rows.getTotalElements());
    }

    @Override
    public ProjectResponse create(VerifiedUser actor, long workspace, ProjectInput input) {
        WorkspaceView parent = access(workspace, actor.getId(), true);
        if (!admin(parent)) {
            throw forbidden();
        }
        if (parent.workspace().isArchived()) {
            throw archived();
        }
        Project project = new Project(workspace, actor.getId());
        ProjectFields.apply(input, project);
        projects.saveAndFlush(project);
        members.saveAndFlush(new ProjectMembership(new ProjectMembershipId(project.getId(), actor.getId()), "MANAGER"));
        return response(parent, project, "MANAGER");
    }

    @Override
    public ProjectResponse get(VerifiedUser actor, long id) {
        WorkspaceView parent = parent(id, actor.getId(), false);
        String role = visibleRole(parent, id, actor.getId());
        return response(parent, projects.findById(id).orElseThrow(this::missing), role);
    }

    @Override
    public ProjectResponse edit(VerifiedUser actor, long id, ProjectInput input, long version) {
        WorkspaceView parent = parent(id, actor.getId(), true);
        Project project = writable(parent, id, actor.getId(), version, false);
        if (input.getName() == null && input.getDescription() == null && input.getStartDate() == null
                && input.getTargetDeadline() == null) {
            throw invalid("Supply at least one project field.");
        }
        ProjectFields.apply(input, project);
        projects.flush();
        return response(parent, project, visibleRole(parent, id, actor.getId()));
    }

    @Override
    public ProjectResponse archive(VerifiedUser actor, long id, boolean archive, long version) {
        WorkspaceView parent = parent(id, actor.getId(), true);
        Project project = writable(parent, id, actor.getId(), version, !archive);
        project.archive(archive);
        projects.flush();
        return response(parent, project, visibleRole(parent, id, actor.getId()));
    }

    @Override
    public PageResponse<MemberResponse> members(VerifiedUser actor, long id, int page, int size) {
        WorkspaceView parent = parent(id, actor.getId(), false);
        visibleRole(parent, id, actor.getId());
        Page<MemberView> rows = members.roster(id, pagination(page, size));
        return new PageResponse<>(rows.map(row -> new MemberResponse(Long.toString(row.userId()),
                row.name(), row.role())).getContent(), page, size, rows.getTotalElements());
    }

    @Override
    public void changeRole(VerifiedUser actor, long id, long target, String role, long version) {
        change(actor.getId(), id, target, role, version, false);
    }

    @Override
    public void remove(VerifiedUser actor, long id, long target, long version) {
        change(actor.getId(), id, target, null, version, true);
    }

    private void change(long actor, long id, long target, String role, long version, boolean remove) {
        WorkspaceView parent = parent(id, actor, true);
        Project project = writable(parent, id, actor, version, false);
        if (!remove && !"MANAGER".equals(role) && !"MEMBER".equals(role)) {
            throw invalid("Choose MANAGER or MEMBER.");
        }
        ProjectMembership member = members.findById(new ProjectMembershipId(id, target)).orElseThrow(this::missing);
        if (!"MANAGER".equals(role)) {
            guard.requireReplacement(id, member);
        }
        if (remove) {
            members.delete(member);
        } else {
            member.changeRole(role);
        }
        project.touch();
        members.flush();
        if (!"MANAGER".equals(role) && !"ADMIN".equals(workspaceRole(project.getWorkspaceId(), target))) {
            members.revoke(project.getWorkspaceId(), id, target, actor, false);
        }
    }

    private WorkspaceView parent(long id, long actor, boolean write) {
        return access(projects.parent(id).orElseThrow(this::missing), actor, write);
    }

    // FOR SHARE keeps membership stable through a paged read. Writers lock the same parent first.
    private WorkspaceView access(long id, long actor, boolean write) {
        Workspace workspace = (write ? workspaces.lockForMember(id, actor) : workspaces.readForMember(id, actor))
                .orElseThrow(this::missing);
        String role = workspaceRole(id, actor);
        if (workspace.isArchived() && !"ADMIN".equals(role)) {
            throw missing();
        }
        return new WorkspaceView(workspace, role);
    }

    private String workspaceRole(long workspace, long user) {
        return memberships.findById(new MembershipId(workspace, user)).orElseThrow(this::missing).getRole();
    }

    private String visibleRole(WorkspaceView parent, long id, long actor) {
        String role = members.findById(new ProjectMembershipId(id, actor))
                .map(ProjectMembership::getRole).orElse(null);
        if (role == null && !admin(parent)) {
            throw missing();
        }
        return role;
    }

    private boolean admin(WorkspaceView parent) {
        return "ADMIN".equals(parent.role());
    }

    private Project writable(WorkspaceView parent, long id, long actor, long version, boolean restore) {
        String role = visibleRole(parent, id, actor);
        if (!admin(parent) && !"MANAGER".equals(role)) {
            throw forbidden();
        }
        Project project = projects.lock(parent.workspace().getId(), id).orElseThrow(this::missing);
        if (version < 0) {
            throw invalid("Supply a nonnegative project version.");
        }
        if (project.getVersion() != version) {
            throw new WorkspaceException(409, "STALE_PROJECT", "Reload the project before editing.");
        }
        if (parent.workspace().isArchived() || project.isArchived() != restore) {
            throw archived();
        }
        return project;
    }

    private ProjectResponse response(WorkspaceView parent, Project project, String role) {
        return new ProjectResponse(Long.toString(project.getId()), Long.toString(project.getWorkspaceId()),
                project.getName(), project.getDescription(), project.getStartDate(), project.getTargetDeadline(),
                Long.toString(project.getCreatedBy()), project.isArchived(), parent.workspace().isArchived(), role,
                admin(parent) || "MANAGER".equals(role), project.getVersion(), project.getGraphVersion());
    }

    private PageRequest pagination(int page, int size) {
        if (page < 0 || size < 1 || size > 100 || (long) page * size > Integer.MAX_VALUE) {
            throw invalid("Check pagination.");
        }
        return PageRequest.of(page, size);
    }

    private WorkspaceException missing() {
        return new WorkspaceException(404, "PROJECT_NOT_FOUND", "Project or membership unavailable.");
    }

    private WorkspaceException forbidden() {
        return new WorkspaceException(403, "PROJECT_FORBIDDEN", "Insufficient project permissions.");
    }

    private WorkspaceException archived() {
        return new WorkspaceException(409, "PROJECT_STATE_CONFLICT", "Check workspace and project archive status.");
    }
}
