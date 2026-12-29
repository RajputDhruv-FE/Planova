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
import com.planova.backend.invitation.entity.WorkspaceInvite;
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
            PlatformTransactionManager manager) {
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
    public PendingInvitation create(VerifiedUser actor, long workspaceId, String email, String role) {
        IssuedInvitation issued = transaction.execute(status -> {
            Workspace workspace = admin(workspaceId, actor.getId());
            String recipient = normalize(email);
            if (!"ADMIN".equals(role) && !"MEMBER".equals(role)) {
                throw InvitationException.invalid();
            }
            lockSender(actor);
            Instant now = invites.currentTime();
            invites.expire(workspaceId, recipient, now);
            if (invites.existsByWorkspaceIdAndEmailAndStatus(workspaceId, recipient, "PENDING")) {
                throw duplicate();
            }
            checkSend(workspaceId, actor.getId(), recipient);
            String token = tokens.issue();
            WorkspaceInvite invitation = new WorkspaceInvite(workspaceId, recipient, role, actor.getId(),
                    tokens.digest(token), now);
            return issue(workspace, invitation, token, "CREATE");
        });
        return deliver(issued);
    }

    @Override
    @Transactional(propagation = Propagation.NEVER)
    public PendingInvitation resend(VerifiedUser actor, long workspaceId, long id, long version) {
        IssuedInvitation issued = transaction.execute(status -> {
            Workspace workspace = admin(workspaceId, actor.getId());
            lockSender(actor);
            WorkspaceInvite invitation = current(workspaceId, id, version);
            checkSend(workspaceId, actor.getId(), invitation.getEmail());
            String token = tokens.issue();
            invitation.rotate(actor.getId(), tokens.digest(token), invites.currentTime());
            return issue(workspace, invitation, token, "RESEND");
        });
        return deliver(issued);
    }

    private void lockSender(VerifiedUser actor) {
        invites.lockSender(actor.getId()).orElseThrow(InvitationException::unavailable);
    }

    private void checkSend(long workspaceId, long actor, String email) {
        if (invites.memberCount(workspaceId, email) > 0) {
            throw duplicate();
        }
        long delay = invites.retryAfter(actor, workspaceId, email);
        if (delay > 0) {
            throw InvitationException.limited(delay);
        }
    }

    private IssuedInvitation issue(Workspace workspace, WorkspaceInvite invitation, String token, String action) {
        EmailMessage message;
        try {
            message = mail.render(invitation.getEmail(), workspace.getName(), invitation.getRole(), token);
        } catch (IllegalArgumentException invalid) {
            throw InvitationException.invalid();
        }
        invites.saveAndFlush(invitation);
        invites.audit(invitation.getId(), invitation.getInvitedBy(), action);
        return new IssuedInvitation(workspace.getId(), invitation.getId(), tokens.digest(token),
                message, response(invitation));
    }

    // NEVER on issuance prevents a surrounding transaction from deferring the commit until after SMTP.
    private PendingInvitation deliver(IssuedInvitation issued) {
        boolean sent = sendOnce(issued.message());
        return transaction.execute(status -> {
            WorkspaceInvite row = invites.findByWorkspaceIdAndTokenHash(issued.workspaceId(), issued.digest())
                    .orElse(null);
            Instant now = invites.currentTime();
            if (row == null || !row.isPending(now) || row.getVersion() != issued.pending().getVersion()) {
                // A new generation, revocation or acceptance won the race. Do not apply this receipt.
                return issued.pending();
            }
            row.delivered(sent, now);
            invites.flush();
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
    public PageResponse<PendingInvitation> list(VerifiedUser actor, long workspaceId, int page, int size) {
        admin(workspaceId, actor.getId());
        if (page < 0 || size < 1 || size > 100 || (long) page * size > Integer.MAX_VALUE) {
            throw InvitationException.invalid();
        }
        Page<WorkspaceInvite> results = invites.pending(workspaceId, invites.currentTime(), PageRequest.of(page, size));
        return new PageResponse<>(results.map(this::response).getContent(), page, size, results.getTotalElements());
    }

    @Override
    @Transactional
    public void revoke(VerifiedUser actor, long workspaceId, long id, long version) {
        admin(workspaceId, actor.getId());
        WorkspaceInvite invitation = current(workspaceId, id, version);
        invitation.revoke(invites.currentTime());
        invites.audit(id, actor.getId(), "REVOKE");
    }

    private WorkspaceInvite current(long workspaceId, long id, long version) {
        if (version < 0) {
            throw InvitationException.invalid();
        }
        WorkspaceInvite invitation = invites.findByWorkspaceIdAndId(workspaceId, id)
                .orElseThrow(InvitationException::unavailable);
        if (!invitation.isPending(invites.currentTime())) {
            throw InvitationException.unavailable();
        }
        if (version != invitation.getVersion()) {
            throw new InvitationException(409, "STALE_INVITATION", "Reload the invitation before editing.");
        }
        return invitation;
    }

    private Workspace admin(long workspaceId, long actor) {
        Workspace workspace = workspaces.lockForMember(workspaceId, actor).orElseThrow(InvitationException::unavailable);
        Membership member = members.findById(new MembershipId(workspaceId, actor))
                .orElseThrow(InvitationException::unavailable);
        if (workspace.isArchived()) {
            throw InvitationException.unavailable();
        }
        if (!"ADMIN".equals(member.getRole())) {
            throw new InvitationException(403, "INVITATION_FORBIDDEN", "Administrator access required.");
        }
        return workspace;
    }

    @Override
    @Transactional
    public Preview preview(String token) {
        String digest = digest(token);
        Workspace workspace = lockScope(digest);
        WorkspaceInvite invitation = validLink(workspace, digest);
        return new Preview(workspace.getName(), invitation.getRole(), invitation.getExpiresAt());
    }

    @Override
    @Transactional
    public Accepted accept(VerifiedUser actor, String token) {
        String digest = digest(token);
        Workspace workspace = lockScope(digest);
        WorkspaceInvite invitation = validLink(workspace, digest);
        long actorId = actor.getId();
        String email = users.findById(actorId).orElseThrow(InvitationException::unavailable).getEmail();
        if (!invitation.getEmail().equals(email)) {
            throw InvitationException.unavailable();
        }
        MembershipId key = new MembershipId(workspace.getId(), actorId);
        if (members.existsById(key)) {
            throw duplicate();
        }
        Instant now = invites.currentTime();
        if (!invitation.isPending(now)) {
            throw InvitationException.unavailable();
        }
        members.saveAndFlush(new Membership(key, invitation.getRole()));
        invitation.accept(actorId, now);
        workspace.touch();
        invites.audit(invitation.getId(), actorId, "ACCEPT");
        return new Accepted(Long.toString(workspace.getId()));
    }

    private Workspace lockScope(String digest) {
        long id = invites.scope(digest).orElseThrow(InvitationException::unavailable);
        return workspaces.lockForInvitation(id).orElseThrow(InvitationException::unavailable);
    }

    private WorkspaceInvite validLink(Workspace workspace, String digest) {
        WorkspaceInvite invitation = invites.findByWorkspaceIdAndTokenHash(workspace.getId(), digest)
                .orElseThrow(InvitationException::unavailable);
        Membership issuer = members.findById(new MembershipId(workspace.getId(), invitation.getInvitedBy()))
                .orElseThrow(InvitationException::unavailable);
        if (workspace.isArchived() || !"ADMIN".equals(issuer.getRole()) || !invitation.isPending(invites.currentTime())) {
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

    private PendingInvitation response(WorkspaceInvite row) {
        return new PendingInvitation(Long.toString(row.getId()), row.getEmail(), row.getRole(),
                row.getExpiresAt(), row.getDeliveryStatus(), row.getVersion());
    }
}
