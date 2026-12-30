package com.planova.backend.project.repository;

import com.planova.backend.project.entity.ProjectMembership;
import com.planova.backend.project.entity.ProjectMembershipId;
import com.planova.backend.workspace.repository.MemberView;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface ProjectMemberRepository extends JpaRepository<ProjectMembership, ProjectMembershipId> {
    long countByIdProjectIdAndRole(long projectId, String role);

    @Query("""
            select new com.planova.backend.workspace.repository.MemberView(u.id, u.name, m.role)
            from ProjectMembership m join AuthUser u on u.id = m.id.userId
            where m.id.projectId = :project order by u.id
            """)
    Page<MemberView> roster(long project, Pageable page);

    // Caller holds the workspace lock. One statement revokes and records each affected link.
    @Modifying
    @Query(value = """
            WITH revoked AS (
                UPDATE project_invites i
                SET status='REVOKED', revoked_at=statement_timestamp(),
                    updated_at=statement_timestamp(), version=i.version+1
                FROM projects p WHERE p.id=i.project_id AND p.workspace_id=:workspace
                AND (:project=0 OR p.id=:project) AND i.status='PENDING'
                AND ((i.invited_by=:target AND (:removed OR NOT EXISTS (
                    SELECT 1 FROM project_members m WHERE m.project_id=p.id
                    AND m.user_id=:target AND m.role='MANAGER')))
                OR (:removed AND i.email=(SELECT email FROM users WHERE id=:target)))
                RETURNING i.id
            )
            INSERT INTO project_invite_events(invitation_id,actor_id,action)
            SELECT id,:actor,'REVOKE' FROM revoked
            """, nativeQuery = true)
    int revoke(long workspace, long project, long target, long actor, boolean removed);
}
