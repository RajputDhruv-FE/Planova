package com.planova.backend.auth.service.impl;

import com.planova.backend.auth.entity.RefreshSession;
import com.planova.backend.auth.entity.User;
import com.planova.backend.auth.exception.AuthFailure;
import com.planova.backend.auth.exception.AuthenticationException;
import com.planova.backend.auth.repository.RefreshSessionRepository;
import com.planova.backend.auth.repository.SessionRotation.ConsumedSession;
import com.planova.backend.auth.repository.UserRepository;
import com.planova.backend.auth.security.AccessTokens;
import com.planova.backend.auth.security.RefreshTokens;
import com.planova.backend.auth.service.SessionService;
import com.planova.backend.auth.validation.AuthenticationValidator;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SessionServiceImpl implements SessionService {
    private final AuthenticationValidator validation;
    private final UserRepository users;
    private final RefreshSessionRepository sessions;
    private final AccessTokens tokens;
    private final RefreshTokens refreshTokens;
    private final PasswordEncoder encoder;
    private final String dummyHash;

    @Autowired
    public SessionServiceImpl(AuthenticationValidator validation, PasswordEncoder encoder,
                              UserRepository users, RefreshSessionRepository sessions,
                              AccessTokens tokens, RefreshTokens refreshTokens) {
        this.refreshTokens = refreshTokens;
        this.validation = validation;
        this.users = users;
        this.sessions = sessions;
        this.encoder = encoder;
        this.dummyHash = encoder.encode(UUID.randomUUID().toString());
        this.tokens = tokens;
    }

    @Override
    @Transactional
    public Session login(String email, String password) {
        email = validation.normalizeEmail(email);
        validation.login(email, password);
        Optional<User> account = users.lockForLogin(email);
        // Keep the BCrypt work even when the email is unknown.
        if (!encoder.matches(password, account.map(User::getPasswordHash).orElse(dummyHash)) || account.isEmpty()) {
            throw new AuthenticationException(AuthFailure.INVALID_CREDENTIALS);
        }
        return issue(account.get().getId(), Instant.now().plus(Duration.ofDays(7)));
    }

    @Override
    @Transactional
    public void logout(String raw) {
        if (refreshTokens.valid(raw)) {
            sessions.revoke(RefreshTokens.hash(raw));
        }
    }

    @Override
    @Transactional
    public Session rotate(String raw) {
        if (!refreshTokens.valid(raw)) {
            throw new AuthenticationException(AuthFailure.INVALID_CREDENTIALS);
        }
        ConsumedSession consumed = sessions.consume(RefreshTokens.hash(raw))
                .orElseThrow(() -> new AuthenticationException(AuthFailure.INVALID_CREDENTIALS));
        return issue(consumed.userId(), consumed.expiresAt());
    }

    private Session issue(long user, Instant expires) {
        String refresh = refreshTokens.generate();
        sessions.save(new RefreshSession(user, RefreshTokens.hash(refresh), expires));
        return new Session(tokens.issue(user), refresh, expires);
    }
}
