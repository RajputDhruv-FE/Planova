package com.planova.backend.invitation.service.impl;

import com.planova.backend.auth.security.VerifiedUser;
import com.planova.backend.workspace.dto.response.PageResponse;
import com.planova.backend.invitation.dto.response.PendingInvitation;
import com.planova.backend.invitation.dto.response.Accepted;
import com.planova.backend.invitation.dto.response.Preview;
import com.planova.backend.invitation.service.InvitationService;
import com.planova.backend.invitation.service.InvitationSender;
import com.planova.backend.invitation.service.InvitationMail;
import com.planova.backend.invitation.service.IssuedInvitation;
import com.planova.backend.invitation.entity.Invite;
import com.planova.backend.invitation.entity.WorkspaceInvite;
import com.planova.backend.invitation.service.InvitationScope;
import com.planova.backend.invitation.service.LockedScope;
import com.planova.backend.invitation.repository.InviteStore;
import com.planova.backend.invitation.repository.ProjectInvitationRepository;
import com.planova.backend.project.entity.Project;
import com.planova.backend.project.entity.ProjectMembership;
import com.planova.backend.project.entity.ProjectMembershipId;
import com.planova.backend.project.repository.ProjectRepository;
import com.planova.backend.project.repository.ProjectMemberRepository;
import com.planova.backend.invitation.repository.InvitationRepository;
import com.planova.backend.invitation.security.InvitationTokens;
import com.planova.backend.invitation.exception.InvitationException;
import com.planova.backend.workspace.entity.Workspace;
import com.planova.backend.workspace.entity.Membership;
import com.planova.backend.workspace.entity.MembershipId;
import com.planova.backend.workspace.repository.MembershipRepository;
import com.planova.backend.workspace.repository.WorkspaceRepository;
import com.planova.backend.auth.repository.UserRepository;
import com.planova.backend.auth.validation.AuthenticationValidator;
import com.planova.backend.email.EmailMessage;
import java.time.Instant;
import java.nio.charset.StandardCharsets;
import jakarta.validation.Validator;
import jakarta.validation.constraints.Email;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class InvitationServiceImpl implements InvitationService {
    private record Address(@Email String email) {
        @Override
        public String toString() {
            return "Address[redacted]";
        }
    }

    private final ProjectRepository projects;
    private final ProjectMemberRepository projectMembers;
    private final ProjectInvitationRepository projectInvites;
    private final InvitationRepository invites;
    private final WorkspaceRepository workspaces;
    private final MembershipRepository members;
    private final UserRepository users;
    private final AuthenticationValidator normalization;
    private final Validator validator;
    private final InvitationTokens tokens;
    private final InvitationMail mail;
    private final InvitationSender sender;
    private final TransactionTemplate transaction;

    @Autowired
    public InvitationServiceImpl(InvitationRepository invites, WorkspaceRepository workspaces,
            MembershipRepository members, UserRepository users, AuthenticationValidator normalization,
            Validator validator, InvitationTokens tokens, InvitationMail mail, InvitationSender sender,
            ProjectRepository projects, ProjectMemberRepository projectMembers,
            ProjectInvitationRepository projectInvites, PlatformTransactionManager manager) {
        this.projects = projects;
        this.projectMembers = projectMembers;
        this.projectInvites = projectInvites;
        this.invites = invites;
        this.workspaces = workspaces;
        this.members = members;
        this.users = users;
        this.normalization = normalization;
        this.validator = validator;
        this.tokens = tokens;
        this.mail = mail;
        this.sender = sender;
        this.transaction = new TransactionTemplate(manager);
    }

    @Override
    @Transactional(propagation = Propagation.NEVER)
    public PendingInvitation create(VerifiedUser actor, InvitationScope scope, String email, String role) {
        IssuedInvitation issued = transaction.execute(status -> {
            LockedScope target = admin(scope, actor.getId());
            String recipient = normalize(email);
            if (!(scope.project() ? "MANAGER" : "ADMIN").equals(role) && !"MEMBER".equals(role)) {
                throw InvitationException.invalid();
            }
            lockSender(actor);
            Instant now = invites.currentTime();
            target.store().expire(scope.id(), recipient, now);
            if (target.store().existsByScopeIdAndEmailAndStatus(scope.id(), recipient, "PENDING")) {
                throw duplicate();
            }
            checkSend(target, actor.getId(), recipient);
            String token = tokens.issue();
            Invite invitation = target.store().insert(scope.id(), recipient, role, actor.getId(),
                    tokens.digest(token), now);
            return issue(target, invitation, token, "CREATE");
        });
        return deliver(issued);
    }

    @Override
    @Transactional(propagation = Propagation.NEVER)
    public PendingInvitation resend(VerifiedUser actor, InvitationScope scope, long id, long version) {
        IssuedInvitation issued = transaction.execute(status -> {
            LockedScope target = admin(scope, actor.getId());
            lockSender(actor);
            Invite invitation = current(target, id, version);
            checkSend(target, actor.getId(), invitation.getEmail());
            String token = tokens.issue();
            invitation.rotate(actor.getId(), tokens.digest(token), invites.currentTime());
            return issue(target, invitation, token, "RESEND");
        });
        return deliver(issued);
    }

    private void lockSender(VerifiedUser actor) {
        invites.lockSender(actor.getId()).orElseThrow(InvitationException::unavailable);
    }

    private void checkSend(LockedScope target, long actor, String email) {
        if (target.store().memberCount(target.scope().id(), email) > 0) {
            throw duplicate();
        }
        long delay = target.store().retryAfter(actor, target.scope().id(), email);
        if (delay > 0) {
            throw InvitationException.limited(delay);
        }
    }

    private IssuedInvitation issue(LockedScope target, Invite invitation, String token, String action) {
        EmailMessage message;
        try {
            message = mail.render(invitation.getEmail(), target.label(), invitation.getRole(), token,
                    target.project() != null);
        } catch (IllegalArgumentException invalid) {
            throw InvitationException.invalid();
        }
        target.store().flush();
        target.store().audit(invitation.getId(), invitation.getInvitedBy(), action);
        return new IssuedInvitation(target.scope(), invitation.getId(), tokens.digest(token),
                message, response(invitation));
    }

    // NEVER on issuance prevents a surrounding transaction from deferring the commit until after SMTP.
    private PendingInvitation deliver(IssuedInvitation issued) {
        boolean sent = sendOnce(issued.message());
        return transaction.execute(status -> {
            InviteStore<?> store = issued.scope().project() ? projectInvites : invites;
            Invite row = store.findByScopeIdAndTokenHash(issued.scope().id(), issued.digest())
                    .orElse(null);
            Instant now = invites.currentTime();
            if (row == null || !row.isPending(now) || row.getVersion() != issued.pending().getVersion()) {
                // A new generation, revocation or acceptance won the race. Do not apply this receipt.
                return issued.pending();
            }
            row.delivered(sent, now);
            store.flush();
            return response(row);
        });
    }

    private boolean sendOnce(EmailMessage message) {
        try {
            sender.send(message);
            return true;
        } catch (RuntimeException failure) {
            // Provider exceptions can include the message and the secret link.
            return false;
        }
    }

    @Override
    @Transactional
    public PageResponse<PendingInvitation> list(VerifiedUser actor, InvitationScope scope, int page, int size) {
        LockedScope target = admin(scope, actor.getId());
        if (page < 0 || size < 1 || size > 100 || (long) page * size > Integer.MAX_VALUE) {
            throw InvitationException.invalid();
        }
        Page<? extends Invite> results = target.store().pending(scope.id(), invites.currentTime(),
                PageRequest.of(page, size));
        return new PageResponse<>(results.map(this::response).getContent(), page, size, results.getTotalElements());
    }

    @Override
    @Transactional
    public void revoke(VerifiedUser actor, InvitationScope scope, long id, long version) {
        LockedScope target = admin(scope, actor.getId());
        Invite invitation = current(target, id, version);
        invitation.revoke(invites.currentTime());
        target.store().audit(id, actor.getId(), "REVOKE");
    }

    private Invite current(LockedScope target, long id, long version) {
        if (version < 0) {
            throw InvitationException.invalid();
        }
        Invite invitation = target.store().findByScopeIdAndId(target.scope().id(), id)
                .orElseThrow(InvitationException::unavailable);
        if (!invitation.isPending(invites.currentTime())) {
            throw InvitationException.unavailable();
        }
        if (version != invitation.getVersion()) {
            throw new InvitationException(409, "STALE_INVITATION", "Reload the invitation before editing.");
        }
        return invitation;
    }

    private LockedScope lock(InvitationScope scope, Long actor) {
        long parent = scope.project() ? projects.parent(scope.id()).orElseThrow(InvitationException::unavailable)
                : scope.id();
        Workspace workspace = (actor == null ? workspaces.lockForInvitation(parent)
                : workspaces.lockForMember(parent, actor)).orElseThrow(InvitationException::unavailable);
        if (workspace.isArchived()) {
            throw InvitationException.unavailable();
        }
        if (!scope.project()) {
            return new LockedScope(workspace, null, invites);
        }
        Project project = projects.lock(parent, scope.id()).orElseThrow(InvitationException::unavailable);
        if (project.isArchived()) {
            throw InvitationException.unavailable();
        }
        return new LockedScope(workspace, project, projectInvites);
    }

    private LockedScope admin(InvitationScope scope, long actor) {
        LockedScope target = lock(scope, actor);
        if (!authorized(target, actor)) {
            throw new InvitationException(403, "INVITATION_FORBIDDEN", "Invitation management access required.");
        }
        return target;
    }

    private boolean authorized(LockedScope target, long actor) {
        Membership member = members.findById(new MembershipId(target.workspace().getId(), actor))
                .orElseThrow(InvitationException::unavailable);
        if ("ADMIN".equals(member.getRole())) {
            return true;
        }
        if (target.project() == null) {
            return false;
        }
        ProjectMembership membership = projectMembers.findById(new ProjectMembershipId(target.project().getId(), actor))
                .orElseThrow(InvitationException::unavailable);
        return "MANAGER".equals(membership.getRole());
    }

    @Override
    @Transactional
    public Preview preview(String token) {
        String digest = digest(token);
        LockedScope target = lockScope(digest);
        Invite invitation = validLink(target, digest);
        return new Preview(target.project() == null ? null : target.project().getName(),
                target.workspace().getName(), invitation.getRole(), invitation.getExpiresAt());
    }

    @Override
    @Transactional
    public Accepted accept(VerifiedUser actor, String token) {
        String digest = digest(token);
        LockedScope target = lockScope(digest);
        Invite invitation = validLink(target, digest);
        long actorId = actor.getId();
        String email = users.findById(actorId).orElseThrow(InvitationException::unavailable).getEmail();
        if (!invitation.getEmail().equals(email)) {
            throw InvitationException.unavailable();
        }
        Workspace workspace = target.workspace();
        MembershipId key = new MembershipId(workspace.getId(), actorId);
        boolean joined = members.existsById(key);
        Project project = target.project();
        if (project == null && joined) {
            throw duplicate();
        }
        if (!joined) {
            if (project != null) {
                reconcileWorkspaceLink(workspace.getId(), email, actorId);
            }
            members.saveAndFlush(new Membership(key, project == null ? invitation.getRole() : "MEMBER"));
            workspace.touch();
        }
        if (project != null) {
            ProjectMembershipId projectKey = new ProjectMembershipId(project.getId(), actorId);
            if (projectMembers.existsById(projectKey)) {
                throw duplicate();
            }
            projectMembers.saveAndFlush(new ProjectMembership(projectKey, invitation.getRole()));
            project.touch();
        }
        Instant now = invites.currentTime();
        if (!invitation.isPending(now)) {
            throw InvitationException.unavailable();
        }
        invitation.accept(actorId, now);
        target.store().audit(invitation.getId(), actorId, "ACCEPT");
        return new Accepted(project == null ? null : Long.toString(project.getId()), Long.toString(workspace.getId()));
    }

    private void reconcileWorkspaceLink(long workspace, String email, long actor) {
        WorkspaceInvite pending = invites.findByScopeIdAndEmailAndStatus(workspace, email, "PENDING").orElse(null);
        Instant now = invites.currentTime();
        if (pending == null || !pending.isPending(now)) {
            return;
        }
        if ("ADMIN".equals(pending.getRole())) {
            throw new InvitationException(409, "WORKSPACE_ADMIN_INVITATION_PENDING",
                    "Resolve the workspace administrator invitation first.");
        }
        pending.revoke(now);
        invites.audit(pending.getId(), actor, "REVOKE");
    }

    private LockedScope lockScope(String digest) {
        Long workspace = invites.scope(digest).orElse(null);
        Long project = projectInvites.scope(digest).orElse(null);
        if ((workspace == null) == (project == null)) {
            throw InvitationException.unavailable();
        }
        return lock(project == null ? new InvitationScope(workspace, false) : new InvitationScope(project, true), null);
    }

    private Invite validLink(LockedScope target, String digest) {
        Invite invitation = target.store().findByScopeIdAndTokenHash(target.scope().id(), digest)
                .orElseThrow(InvitationException::unavailable);
        if (!authorized(target, invitation.getInvitedBy()) || !invitation.isPending(invites.currentTime())) {
            throw InvitationException.unavailable();
        }
        return invitation;
    }

    private String normalize(String value) {
        if (value == null) {
            throw InvitationException.invalid();
        }
        String email = normalization.normalizeEmail(value);
        if (email.isEmpty() || email.length() > 254 || email.indexOf(0) >= 0
                || !StandardCharsets.UTF_8.newEncoder().canEncode(email)
                || !validator.validate(new Address(email)).isEmpty()) {
            throw InvitationException.invalid();
        }
        return email;
    }

    private String digest(String token) {
        if (token == null || token.length() != 43 || !token.matches("[A-Za-z0-9_-]{43}")) {
            throw InvitationException.unavailable();
        }
        return tokens.digest(token);
    }

    private InvitationException duplicate() {
        return new InvitationException(409, "INVITATION_CONFLICT", "Membership or pending invitation already exists.");
    }

    private PendingInvitation response(Invite row) {
        return new PendingInvitation(Long.toString(row.getId()), row.getEmail(), row.getRole(),
                row.getExpiresAt(), row.getDeliveryStatus(), row.getVersion());
    }
}
