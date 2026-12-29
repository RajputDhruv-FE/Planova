package com.planova.backend.workspace.repository;

import com.planova.backend.workspace.entity.Membership;
import com.planova.backend.workspace.entity.MembershipId;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface MembershipRepository extends JpaRepository<Membership, MembershipId> {
    long countByIdWorkspaceIdAndRole(long workspaceId, String role);

    // The caller holds the workspace write lock. Invalidate all outstanding links in one statement.
    @Modifying
    @Query(value = """
            WITH revoked AS (
                UPDATE workspace_invites
                SET status = 'REVOKED', revoked_at = statement_timestamp(),
                    updated_at = statement_timestamp(), version = version + 1
                WHERE workspace_id = :workspaceId AND invited_by = :inviter AND status = 'PENDING'
                RETURNING id
            )
            INSERT INTO workspace_invite_events(invitation_id, actor_id, action)
            SELECT id, :actor, 'REVOKE' FROM revoked
            """, nativeQuery = true)
    int revokePendingInvitations(long workspaceId, long inviter, long actor);

    @Query("""
            select new com.planova.backend.workspace.repository.MemberView(u.id, u.name, m.role)
            from Membership m join AuthUser u on u.id = m.id.userId
            where m.id.workspaceId = :workspaceId order by u.id
            """)
    Page<MemberView> roster(long workspaceId, Pageable page);
}
