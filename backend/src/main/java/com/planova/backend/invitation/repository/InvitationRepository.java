package com.planova.backend.invitation.repository;

import com.planova.backend.invitation.entity.WorkspaceInvite;
import java.time.Instant;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Modifying;

public interface InvitationRepository extends InviteStore<WorkspaceInvite> {
    @Override
    default WorkspaceInvite insert(long scope, String recipient, String role, long sender, String digest, Instant now) {
        return saveAndFlush(new WorkspaceInvite(scope, recipient, role, sender, digest, now));
    }

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<WorkspaceInvite> findByScopeIdAndEmailAndStatus(long scope, String email, String status);

    @Query("""
            select count(m) from Membership m join AuthUser u on u.id = m.id.userId
            where m.id.workspaceId = :workspaceId and u.email = :email
            """)
    long memberCount(long workspaceId, String email);

    @Query(value = "SELECT id FROM users WHERE id = :actor FOR UPDATE", nativeQuery = true)
    Optional<Long> lockSender(long actor);

    @Query(value = "SELECT clock_timestamp()", nativeQuery = true)
    Instant currentTime();

    @Modifying
    @Query(value = """
            INSERT INTO workspace_invite_events(invitation_id,actor_id,action)
            VALUES (:invite,:actor,:action)
            """, nativeQuery = true)
    void audit(long invite, long actor, String action);

    // Workspace and sender locks serialize both budgets, including across server instances.
    @Query(value = """
            SELECT coalesce(ceil(extract(epoch FROM (max(boundary) + interval '1 hour' - clock_timestamp()))),0)::bigint
            FROM (
                (SELECT occurred_at AS boundary FROM (
                    SELECT occurred_at FROM workspace_invite_events
                    WHERE actor_id=:actor AND action IN ('CREATE','RESEND')
                    UNION ALL
                    SELECT occurred_at FROM project_invite_events
                    WHERE actor_id=:actor AND action IN ('CREATE','RESEND')
                 ) AS sends
                 WHERE occurred_at > clock_timestamp() - interval '1 hour'
                 ORDER BY occurred_at DESC OFFSET 9 LIMIT 1)
                UNION ALL
                (SELECT e.occurred_at FROM workspace_invite_events e
                 JOIN workspace_invites i ON i.id=e.invitation_id
                 WHERE i.workspace_id=:workspaceId AND i.email=:email AND e.action IN ('CREATE','RESEND')
                 AND e.occurred_at > clock_timestamp() - interval '1 hour'
                 ORDER BY e.occurred_at DESC OFFSET 2 LIMIT 1)
            ) AS limits
            """, nativeQuery = true)
    long retryAfter(long actor, long workspaceId, String email);
}
