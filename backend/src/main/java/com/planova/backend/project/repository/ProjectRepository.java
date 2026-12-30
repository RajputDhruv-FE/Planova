package com.planova.backend.project.repository;

import com.planova.backend.project.entity.Project;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface ProjectRepository extends JpaRepository<Project, Long> {
    @Query("select p.workspaceId from Project p where p.id = :id")
    Optional<Long> parent(long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Project p where p.id = :id and p.workspaceId = :workspace")
    Optional<Project> lock(long workspace, long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select p from Project p where p.workspaceId = :workspace and exists
            (select 1 from ProjectMembership m where m.id.projectId = p.id and m.id.userId = :user)
            order by p.id
            """)
    List<Project> lockJoined(long workspace, long user);

    @Query("""
            select new com.planova.backend.project.repository.ProjectView(p, m.role)
            from Project p left join ProjectMembership m on m.id.projectId = p.id and m.id.userId = :actor
            where p.workspaceId = :workspace and (:admin = true or m.role is not null)
            and ((:archived = true and p.archivedAt is not null) or (:archived = false and p.archivedAt is null))
            and locate(lower(:search), lower(p.name)) > 0 order by p.id desc
            """)
    Page<ProjectView> visible(long workspace, long actor, boolean admin, boolean archived,
            String search, Pageable page);
}
