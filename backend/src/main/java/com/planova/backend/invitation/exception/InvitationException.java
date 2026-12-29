package com.planova.backend.invitation.exception;



public final class InvitationException extends RuntimeException {
    private final int status;
    private final String code;
    private final long retryAfter;

    public InvitationException(int status, String code, String detail) {
        this(status, code, detail, 0);
    }

    private InvitationException(int status, String code, String detail, long retryAfter) {
        super(detail);
        this.status = status;
        this.code = code;
        this.retryAfter = retryAfter;
    }

    public static InvitationException limited(long seconds) {
        return new InvitationException(429, "INVITATION_RATE_LIMITED", "Please try again later.", seconds);
    }

    public static InvitationException unavailable() {
        return new InvitationException(404, "INVITATION_UNAVAILABLE", "Invitation unavailable or expired.");
    }

    public static InvitationException invalid() {
        return new InvitationException(422, "VALIDATION_FAILED", "Check the supplied invitation details.");
    }

    public int getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }

    public long getRetryAfter() {
        return retryAfter;
    }
}
