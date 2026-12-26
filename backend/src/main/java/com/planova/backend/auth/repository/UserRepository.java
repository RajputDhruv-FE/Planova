package com.planova.backend.auth.repository;

import com.planova.backend.auth.entity.User;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface UserRepository extends JpaRepository<User, Long>, RegistrationInsert {
    // Keep server wall time and increment even on a same-name edit. Clear stale managed state.
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = """
            UPDATE users SET name = ?2, version = version + 1, updated_at = clock_timestamp()
            WHERE id = ?1 AND version = ?3
            """, nativeQuery = true)
    int rename(long id, String name, long version);

    @Query(value = "SELECT * FROM users WHERE id = ?1 FOR UPDATE", nativeQuery = true)
    Optional<User> lockForPasswordChange(long id);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = """
            UPDATE users SET password_hash = ?2, updated_at = clock_timestamp(), version = version + 1
            WHERE id = ?1 AND password_hash IS NOT NULL
            """, nativeQuery = true)
    int replacePassword(long id, String hash);

    @Query(value = "SELECT * FROM users WHERE email = ?1 FOR SHARE", nativeQuery = true)
    Optional<User> lockForLogin(String email);

    @Query(value = "SELECT * FROM users WHERE id = ?1 FOR SHARE", nativeQuery = true)
    Optional<User> lockForSession(long id);

    default Optional<Long> insertExternalIfAbsent(String name, String email) {
        return insertIfAbsent(name, email, null);
    }
}
