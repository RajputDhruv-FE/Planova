package com.planova.backend.workspace.repository;

import com.planova.backend.workspace.entity.Membership;
import com.planova.backend.workspace.entity.MembershipId;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface MembershipRepository extends JpaRepository<Membership, MembershipId> {
    long countByIdWorkspaceIdAndRole(long workspaceId, String role);

    @Query("""
            select new com.planova.backend.workspace.repository.MemberView(u.id, u.name, m.role)
            from Membership m join AuthUser u on u.id = m.id.userId
            where m.id.workspaceId = :workspaceId order by u.id
            """)
    Page<MemberView> roster(long workspaceId, Pageable page);
}
