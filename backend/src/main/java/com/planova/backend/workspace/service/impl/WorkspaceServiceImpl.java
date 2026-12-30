package com.planova.backend.workspace.service.impl;

import com.planova.backend.auth.security.VerifiedUser;
import com.planova.backend.project.service.ProjectMembershipGuard;
import com.planova.backend.workspace.dto.response.MemberResponse;
import com.planova.backend.workspace.dto.response.PageResponse;
import com.planova.backend.workspace.dto.response.WorkspaceResponse;
import com.planova.backend.workspace.service.WorkspaceService;
import com.planova.backend.workspace.repository.MembershipRepository;
import com.planova.backend.workspace.repository.WorkspaceRepository;
import com.planova.backend.workspace.repository.WorkspaceView;
import com.planova.backend.workspace.repository.MemberView;
import com.planova.backend.workspace.entity.Workspace;
import com.planova.backend.workspace.entity.Membership;
import com.planova.backend.workspace.entity.MembershipId;
import com.planova.backend.workspace.exception.WorkspaceException;
import java.nio.charset.StandardCharsets;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class WorkspaceServiceImpl implements WorkspaceService {
    private static final String ADMIN = "ADMIN";
    private final WorkspaceRepository workspaces;
    private final MembershipRepository memberships;
    private final ProjectMembershipGuard projects;

    @Autowired
    public WorkspaceServiceImpl(WorkspaceRepository workspaces, MembershipRepository memberships,
            ProjectMembershipGuard projects) {
        this.projects = projects;
        this.workspaces = workspaces;
        this.memberships = memberships;
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<WorkspaceResponse> list(VerifiedUser actor, boolean archived, int page, int size) {
        Page<WorkspaceView> results = workspaces.visible(actor.getId(), archived, pagination(page, size));
        return new PageResponse<>(results.map(this::response).getContent(), page, size, results.getTotalElements());
    }

    @Override
    public WorkspaceResponse create(VerifiedUser actor, String name) {
        Workspace workspace = workspaces.saveAndFlush(new Workspace(validName(name), actor.getId()));
        memberships.saveAndFlush(new Membership(new MembershipId(workspace.getId(), actor.getId()), ADMIN));
        return response(new WorkspaceView(workspace, ADMIN));
    }

    @Override
    public WorkspaceResponse get(VerifiedUser actor, long id) {
        return response(access(actor, id, false));
    }

    @Override
    public WorkspaceResponse rename(VerifiedUser actor, long id, String name, long version) {
        Workspace workspace = writable(actor, id, version, false);
        workspace.rename(validName(name));
        workspaces.flush();
        return response(new WorkspaceView(workspace, ADMIN));
    }

    @Override
    public WorkspaceResponse archive(VerifiedUser actor, long id, boolean archived, long version) {
        Workspace workspace = writable(actor, id, version, !archived);
        workspace.setArchived(archived);
        workspaces.flush();
        return response(new WorkspaceView(workspace, ADMIN));
    }

    @Override
    public PageResponse<MemberResponse> members(VerifiedUser actor, long id, int page, int size) {
        access(actor, id, false);
        Page<MemberView> results = memberships.roster(id, pagination(page, size));
        return new PageResponse<>(results.map(row -> new MemberResponse(Long.toString(row.userId()),
                row.name(), row.role())).getContent(), page, size, results.getTotalElements());
    }

    @Override
    public void changeRole(VerifiedUser actor, long id, long userId, String role, long version) {
        Workspace workspace = writable(actor, id, version, false);
        if (!ADMIN.equals(role) && !"MEMBER".equals(role)) {
            throw invalid("Role must be ADMIN or MEMBER.");
        }
        Membership target = prepareMembershipChange(id, userId, role, actor.getId());
        target.changeRole(role);
        workspace.touch();
    }

    @Override
    public void remove(VerifiedUser actor, long id, long userId, long version) {
        Workspace workspace = writable(actor, id, version, false);
        memberships.delete(prepareMembershipChange(id, userId, null, actor.getId()));
        workspace.touch();
    }

    private Membership prepareMembershipChange(long id, long userId, String nextRole, long actor) {
        Membership target = membership(id, userId);
        if (ADMIN.equals(target.getRole()) && !ADMIN.equals(nextRole)) {
            if (memberships.countByIdWorkspaceIdAndRole(id, ADMIN) <= 1) {
                throw new WorkspaceException(409, "LAST_WORKSPACE_ADMIN", "Appoint another administrator first.");
            }
            memberships.revokePendingInvitations(id, userId, actor);
        }
        if (nextRole == null || (ADMIN.equals(target.getRole()) && !ADMIN.equals(nextRole))) {
            projects.workspaceChange(id, userId, actor, nextRole == null);
        }
        return target;
    }

    private Membership membership(long id, long userId) {
        return memberships.findById(new MembershipId(id, userId)).orElseThrow(this::missing);
    }

    // Shared locks keep access stable through a roster read. PostgreSQL requires a writable
    // transaction for FOR SHARE. Always recheck membership after acquiring the parent lock.
    private WorkspaceView access(VerifiedUser actor, long id, boolean write) {
        Workspace workspace = (write ? workspaces.lockForMember(id, actor.getId())
                : workspaces.readForMember(id, actor.getId())).orElseThrow(this::missing);
        String role = membership(id, actor.getId()).getRole();
        if (workspace.isArchived() && !ADMIN.equals(role)) {
            throw missing();
        }
        return new WorkspaceView(workspace, role);
    }

    private Workspace writable(VerifiedUser actor, long id, long version, boolean expectArchived) {
        WorkspaceView view = access(actor, id, true);
        if (!ADMIN.equals(view.role())) {
            throw new WorkspaceException(403, "WORKSPACE_FORBIDDEN", "Administrator access required.");
        }
        Workspace workspace = view.workspace();
        if (version < 0) {
            throw invalid("A nonnegative workspace version is required.");
        }
        if (workspace.getVersion() != version) {
            throw new WorkspaceException(409, "STALE_WORKSPACE", "Reload the workspace before editing.");
        }
        if (workspace.isArchived() != expectArchived) {
            throw new WorkspaceException(409, "WORKSPACE_STATE_CONFLICT", "Check the workspace archive status.");
        }
        return workspace;
    }

    private WorkspaceResponse response(WorkspaceView view) {
        Workspace workspace = view.workspace();
        return new WorkspaceResponse(Long.toString(workspace.getId()), workspace.getName(),
                Long.toString(workspace.getCreatedBy()), view.role(), workspace.getVersion(), workspace.isArchived());
    }

    private PageRequest pagination(int page, int size) {
        if (page < 0 || size < 1 || size > 100 || (long) page * size > Integer.MAX_VALUE) {
            throw invalid("Use page >= 0 and size between 1 and 100.");
        }
        return PageRequest.of(page, size);
    }

    private String validName(String name) {
        String trimmed = name == null ? "" : name.strip();
        int length = trimmed.codePointCount(0, trimmed.length());
        if (length < 2 || length > 100 || trimmed.indexOf(0) >= 0
                || !StandardCharsets.UTF_8.newEncoder().canEncode(trimmed)) {
            throw invalid("Use 2 to 100 characters for the workspace name.");
        }
        return trimmed;
    }

    private WorkspaceException invalid(String detail) {
        return new WorkspaceException(422, "VALIDATION_FAILED", detail);
    }

    private WorkspaceException missing() {
        return new WorkspaceException(404, "WORKSPACE_NOT_FOUND", "Workspace or membership not found.");
    }
}
