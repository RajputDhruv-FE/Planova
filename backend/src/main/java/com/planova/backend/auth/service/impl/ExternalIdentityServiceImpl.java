package com.planova.backend.auth.service.impl;

import com.planova.backend.auth.entity.User;
import com.planova.backend.auth.entity.UserIdentity;
import com.planova.backend.auth.exception.AuthFailure;
import com.planova.backend.auth.exception.AuthenticationException;
import com.planova.backend.auth.repository.UserIdentityRepository;
import com.planova.backend.auth.repository.UserRepository;
import com.planova.backend.auth.security.LoginRateLimiter;
import com.planova.backend.auth.security.VerifiedIdentity;
import com.planova.backend.auth.service.ExternalIdentityService;
import com.planova.backend.auth.service.SessionService.Session;
import com.planova.backend.auth.validation.AuthenticationValidator;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ExternalIdentityServiceImpl implements ExternalIdentityService {
    private final UserRepository users;
    private final UserIdentityRepository identities;
    private final LoginRateLimiter limiter;
    private final SessionIssuer issuer;
    private final AuthenticationValidator validation;

    @Autowired
    public ExternalIdentityServiceImpl(UserRepository users, UserIdentityRepository identities,
                                       LoginRateLimiter limiter, SessionIssuer issuer, AuthenticationValidator validation) {
        this.users = users;
        this.identities = identities;
        this.limiter = limiter;
        this.issuer = issuer;
        this.validation = validation;
    }

    @Override
    @Transactional
    public Session authenticate(VerifiedIdentity identity) {
        Optional<UserIdentity> existing = identities.findByProviderAndProviderSubject(
                identity.getProvider(), identity.getSubject());
        if (existing.isPresent()) {
            User user = users.lockForSession(existing.get().getUserId())
                    .orElseThrow(() -> new AuthenticationException(AuthFailure.INVALID_CREDENTIALS));
            limiter.checkVerifiedAccount(user.getEmail());
            return issuer.start(user.getId());
        }
        if (!identity.isEligible()) {
            throw new AuthenticationException(AuthFailure.GOOGLE_PROFILE_INCOMPLETE);
        }
        String email = validation.normalizeEmail(identity.getEmail());
        String name = identity.getName().strip();
        validation.externalProfile(name, email);
        limiter.checkVerifiedAccount(email);
        long id = users.insertExternalIfAbsent(name, email)
                .orElseThrow(() -> new AuthenticationException(AuthFailure.ACCOUNT_LINK_REQUIRED));
        if (identities.insertIfAbsent(id, identity.getProvider().name(), identity.getSubject()) != 1) {
            throw new AuthenticationException(AuthFailure.ACCOUNT_LINK_REQUIRED);
        }
        return issuer.start(id);
    }
}
