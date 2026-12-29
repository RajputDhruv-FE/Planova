package com.planova.backend.workspace.repository;

import com.planova.backend.workspace.entity.Workspace;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface WorkspaceRepository extends JpaRepository<Workspace, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select w from Workspace w where w.id = :id")
    Optional<Workspace> lockForInvitation(long id);

    @Query("""
            select new com.planova.backend.workspace.repository.WorkspaceView(w, m.role)
            from Workspace w join Membership m on m.id.workspaceId = w.id
            where m.id.userId = :actor and
              ((:archived = false and w.archivedAt is null) or
               (:archived = true and w.archivedAt is not null and m.role = 'ADMIN'))
            order by w.id desc
            """)
    Page<WorkspaceView> visible(long actor, boolean archived, Pageable page);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select w from Workspace w where w.id = :id and exists
              (select 1 from Membership m where m.id.workspaceId = w.id and m.id.userId = :actor)
            """)
    Optional<Workspace> lockForMember(long id, long actor);

    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("""
            select w from Workspace w where w.id = :id and exists
              (select 1 from Membership m where m.id.workspaceId = w.id and m.id.userId = :actor)
            """)
    Optional<Workspace> readForMember(long id, long actor);
}
