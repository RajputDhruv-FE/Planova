package com.planova.backend.auth.service;

import com.planova.backend.auth.dto.response.UserProfileResponse;

public interface RegistrationService {
    UserProfileResponse register(String name, String email, String password);
}
