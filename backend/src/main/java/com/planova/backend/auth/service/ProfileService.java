package com.planova.backend.auth.service;

import com.planova.backend.auth.security.VerifiedUser;
import com.planova.backend.auth.dto.response.UserProfileResponse;

public interface ProfileService {
    UserProfileResponse find(VerifiedUser user);

    UserProfileResponse rename(VerifiedUser user, String name, long version);

    void changePassword(VerifiedUser user, String current, String replacement);
}
