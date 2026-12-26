package com.planova.backend.auth.service;

import com.planova.backend.auth.security.VerifiedIdentity;

public interface ExternalIdentityService {
    SessionService.Session authenticate(VerifiedIdentity identity);
}
