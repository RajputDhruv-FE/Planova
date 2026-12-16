package com.planova.backend.email;
public final class EmailDeliveryException extends RuntimeException {
    public enum Reason { AUTHENTICATION, MESSAGE_CONSTRUCTION, DELIVERY_UNCONFIRMED }
    private final Reason reason;
    public EmailDeliveryException(Reason reason) {
        super("Email operation failed: " + reason);
        this.reason = reason;
    }
    public Reason reason() { return reason; }
}
