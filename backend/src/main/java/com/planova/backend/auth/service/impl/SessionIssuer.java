package com.planova.backend.auth.service.impl;

import com.planova.backend.auth.entity.RefreshSession;
import com.planova.backend.auth.repository.RefreshSessionRepository;
import com.planova.backend.auth.security.AccessTokens;
import com.planova.backend.auth.security.RefreshTokens;
import com.planova.backend.auth.service.SessionService.Session;
import java.time.Duration;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

// Invoked only inside the authenticated caller's transaction after locking the user.
@Component
final class SessionIssuer {
    private final RefreshSessionRepository sessions;
    private final AccessTokens tokens;
    private final RefreshTokens refreshTokens;

    @Autowired
    SessionIssuer(RefreshSessionRepository sessions, AccessTokens tokens, RefreshTokens refreshTokens) {
        this.sessions = sessions;
        this.tokens = tokens;
        this.refreshTokens = refreshTokens;
    }

    Session start(long user) {
        return issue(user, Instant.now().plus(Duration.ofDays(7)));
    }

    Session issue(long user, Instant expires) {
        String refresh = refreshTokens.generate();
        sessions.save(new RefreshSession(user, RefreshTokens.hash(refresh), expires));
        return new Session(tokens.issue(user), refresh, expires);
    }
}
