package com.planova.backend.auth.exception;

public enum AuthFailure {
    EMAIL_EXISTS,
    INVALID_CREDENTIALS,
    INVALID_ACCESS_TOKEN,
    CURRENT_PASSWORD_INVALID,
    STALE_PROFILE,
    ORIGIN_DENIED,
    VALIDATION_FAILED
}
