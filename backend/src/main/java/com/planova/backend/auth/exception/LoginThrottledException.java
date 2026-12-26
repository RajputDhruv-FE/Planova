package com.planova.backend.auth.exception;

public final class LoginThrottledException extends RuntimeException {
    private final long retryAfterSeconds;

    public LoginThrottledException(long retryAfterSeconds) {
        this(retryAfterSeconds, false);
    }

    public LoginThrottledException(long retryAfterSeconds, boolean challenge) {
        super(challenge ? "AUTH_CHALLENGE_LIMITED" : "LOGIN_RATE_LIMITED");
        this.retryAfterSeconds = retryAfterSeconds;
    }

    public long getRetryAfterSeconds() {
        return retryAfterSeconds;
    }
}
