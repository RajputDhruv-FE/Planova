package com.planova.backend.auth.service.impl;

import com.planova.backend.auth.dto.response.UserProfileResponse;
import com.planova.backend.auth.exception.AuthFailure;
import com.planova.backend.auth.exception.AuthenticationException;
import com.planova.backend.auth.mapper.UserMapper;
import com.planova.backend.auth.repository.RefreshSessionRepository;
import com.planova.backend.auth.repository.UserRepository;
import com.planova.backend.auth.security.VerifiedUser;
import com.planova.backend.auth.service.ProfileService;
import com.planova.backend.auth.validation.AuthenticationValidator;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProfileServiceImpl implements ProfileService {
    private final AuthenticationValidator validation;
    private final UserRepository users;
    private final UserMapper mapper;
    private final PasswordEncoder encoder;
    private final RefreshSessionRepository sessions;

    @Autowired
    public ProfileServiceImpl(AuthenticationValidator validation, UserRepository users,
                              UserMapper mapper, PasswordEncoder encoder,
                              RefreshSessionRepository sessions) {
        this.validation = validation;
        this.users = users;
        this.mapper = mapper;
        this.encoder = encoder;
        this.sessions = sessions;
    }

    @Override
    @Transactional(readOnly = true)
    public UserProfileResponse find(VerifiedUser user) {
        return users.findById(user.getId()).map(mapper::toProfile)
                .orElseThrow(() -> new AuthenticationException(AuthFailure.INVALID_ACCESS_TOKEN));
    }

    @Override
    @Transactional
    public UserProfileResponse rename(VerifiedUser user, String name, long version) {
        name = name.strip();
        validation.rename(name, version);
        if (users.rename(user.getId(), name, version) != 1) {
            throw new AuthenticationException(AuthFailure.STALE_PROFILE);
        }
        return find(user);
    }

    @Override
    @Transactional
    public void changePassword(VerifiedUser user, String current, String replacement) {
        validation.changePassword(current, replacement);
        long id = user.getId();
        String hash = users.lockPassword(id)
                .orElseThrow(() -> new AuthenticationException(AuthFailure.CURRENT_PASSWORD_INVALID));
        if (!encoder.matches(current, hash)) {
            throw new AuthenticationException(AuthFailure.CURRENT_PASSWORD_INVALID);
        }
        if (users.replacePassword(id, encoder.encode(replacement)) != 1) {
            throw new IllegalStateException("Locked account unavailable");
        }
        sessions.revokeAll(id);
    }
}
