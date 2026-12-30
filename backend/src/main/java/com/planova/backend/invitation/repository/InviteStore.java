package com.planova.backend.invitation.repository;

import com.planova.backend.invitation.entity.Invite;
import java.time.Instant;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.NoRepositoryBean;

@NoRepositoryBean
public interface InviteStore<T extends Invite> extends JpaRepository<T, Long> {
    Invite insert(long scope, String recipient, String role, long sender, String digest, Instant now);

    void audit(long invite, long actor, String action);

    long memberCount(long scope, String email);

    long retryAfter(long actor, long scope, String email);

    @Query("select i.scopeId from #{#entityName} i where i.tokenHash = :digest")
    Optional<Long> scope(String digest);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<T> findByScopeIdAndId(long scopeId, long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<T> findByScopeIdAndTokenHash(long scopeId, String tokenHash);

    @Query("""
            select i from #{#entityName} i where i.scopeId = :scopeId
            and i.status = 'PENDING' and i.expiresAt > :now order by i.id desc
            """)
    Page<T> pending(long scopeId, Instant now, Pageable pageable);

    boolean existsByScopeIdAndEmailAndStatus(long scopeId, String email, String status);

    @Modifying
    @Query("""
            update #{#entityName} i set i.status = 'EXPIRED', i.updatedAt = :now, i.version = i.version + 1
            where i.scopeId = :scopeId and i.email = :email and i.status = 'PENDING' and i.expiresAt <= :now
            """)
    void expire(long scopeId, String email, Instant now);
}
