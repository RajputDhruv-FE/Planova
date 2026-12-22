package com.planova.backend.auth.repository;

import com.planova.backend.auth.entity.RefreshSession;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface RefreshSessionRepository extends JpaRepository<RefreshSession, Long>, SessionRotation {
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """
            UPDATE refresh_sessions SET revoked_at = clock_timestamp()
            WHERE token_hash = ?1 AND revoked_at IS NULL
            """, nativeQuery = true)
    int revoke(String hash);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """
            UPDATE refresh_sessions SET revoked_at = clock_timestamp()
            WHERE user_id = ?1 AND revoked_at IS NULL
            """, nativeQuery = true)
    int revokeAll(long userId);
}
