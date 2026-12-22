package com.planova.backend.auth.service.impl;

import com.planova.backend.auth.dto.response.UserProfileResponse;
import com.planova.backend.auth.exception.AuthFailure;
import com.planova.backend.auth.exception.AuthenticationException;
import com.planova.backend.auth.mapper.UserMapper;
import com.planova.backend.auth.repository.UserRepository;
import com.planova.backend.auth.service.RegistrationService;
import com.planova.backend.auth.validation.AuthenticationValidator;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RegistrationServiceImpl implements RegistrationService {
    private final AuthenticationValidator validation;
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final UserMapper mapper;

    @Autowired
    public RegistrationServiceImpl(AuthenticationValidator validation, UserRepository users,
                                   PasswordEncoder encoder, UserMapper mapper) {
        this.validation = validation;
        this.users = users;
        this.encoder = encoder;
        this.mapper = mapper;
    }

    @Override
    @Transactional
    public UserProfileResponse register(String name, String email, String password) {
        name = name.strip();
        email = validation.normalizeEmail(email);
        validation.registration(name, email, password);
        Long id = users.insertIfAbsent(name, email, encoder.encode(password))
                .orElseThrow(() -> new AuthenticationException(AuthFailure.EMAIL_EXISTS));
        return mapper.toProfile(users.findById(id)
                .orElseThrow(() -> new IllegalStateException("Inserted account unavailable")));
    }
}
