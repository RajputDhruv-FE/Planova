package com.planova.backend.auth.exception;

import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;

/** Explicit domain reason with safe field messages only. */
public final class AuthenticationException extends RuntimeException {
    private final AuthFailure failure;
    private final Map<String, String> fields;

    public AuthenticationException(AuthFailure failure) {
        this(failure, Map.of());
    }

    public AuthenticationException(AuthFailure failure, Map<String, String> fields) {
        super(failure.name());
        this.failure = failure;
        this.fields = Collections.unmodifiableMap(new TreeMap<>(fields));
    }

    public AuthFailure getFailure() {
        return failure;
    }

    public Map<String, String> getFields() {
        return fields;
    }
}
