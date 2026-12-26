package com.planova.backend.auth.exception;

public final class LoginThrottledException extends RuntimeException {
    private final long retryAfterSeconds;

    public LoginThrottledException(long retryAfterSeconds) {
        this(retryAfterSeconds, false);
    }

    public LoginThrottledException(long retryAfterSeconds, boolean start) {
        super(start ? "OAUTH_START_LIMITED" : "LOGIN_RATE_LIMITED");
        this.retryAfterSeconds = retryAfterSeconds;
    }

    public long getRetryAfterSeconds() {
        return retryAfterSeconds;
    }
}
