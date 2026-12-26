package com.planova.backend.auth.repository;

import com.planova.backend.auth.entity.IdentityProvider;
import com.planova.backend.auth.entity.UserIdentity;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

public interface UserIdentityRepository extends Repository<UserIdentity, Long> {
    Optional<UserIdentity> findByProviderAndProviderSubject(IdentityProvider provider, String subject);

    List<UserIdentity> findByUserId(long userId);

    @Modifying(flushAutomatically = true)
    @Query(value = """
            INSERT INTO user_identities (user_id, provider, provider_subject) VALUES (?1, ?2, ?3)
            ON CONFLICT DO NOTHING
            """, nativeQuery = true)
    int insertIfAbsent(long userId, String provider, String subject);
}
