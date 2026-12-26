package com.planova.backend.auth.validation;

import com.planova.backend.auth.exception.AuthFailure;
import com.planova.backend.auth.exception.AuthenticationException;
import jakarta.validation.Validator;
import jakarta.validation.constraints.Email;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
public class AuthenticationValidator {
    // Jakarta Validation target for the normalized value, never bound from JSON.
    private record Address(@Email String email) {
    }

    private final Validator validator;

    @Autowired
    public AuthenticationValidator(Validator validator) {
        this.validator = validator;
    }

    public String normalizeEmail(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }

    public void registration(String name, String email, String password) {
        Map<String, String> errors = new TreeMap<>();
        checkName(name, errors);
        if (email.isEmpty() || email.length() > 254 || !validator.validate(new Address(email)).isEmpty()) {
            errors.put("email", "Enter a valid email address of at most 254 characters.");
        }
        checkPassword("password", password, errors);
        rejectInvalid(errors);
    }

    public void externalProfile(String name, String email) {
        int length = name.codePointCount(0, name.length());
        if (length < 2 || length > 100 || name.indexOf(0) >= 0 || email.isEmpty() || email.length() > 254
                || !validator.validate(new Address(email)).isEmpty()) {
            throw new AuthenticationException(AuthFailure.GOOGLE_PROFILE_INCOMPLETE);
        }
    }

    public void login(String email, String password) {
        if (email.isEmpty() || email.length() > 254 || !validLength(password)) {
            throw new AuthenticationException(AuthFailure.INVALID_CREDENTIALS);
        }
    }

    public void rename(String name, long version) {
        Map<String, String> errors = new TreeMap<>();
        checkName(name, errors);
        if (version < 0) {
            errors.put("version", "Supply the current profile version.");
        }
        rejectInvalid(errors);
    }

    public void changePassword(String current, String replacement) {
        Map<String, String> errors = new TreeMap<>();
        checkPassword("currentPassword", current, errors);
        checkPassword("newPassword", replacement, errors);
        rejectInvalid(errors);
    }

    private void checkName(String name, Map<String, String> errors) {
        int length = name.codePointCount(0, name.length());
        if (length < 2 || length > 100) {
            errors.put("name", "Use 2 to 100 characters.");
        }
    }

    private boolean validLength(String password) {
        int bytes = password.getBytes(StandardCharsets.UTF_8).length;
        return bytes >= 8 && bytes <= 72;
    }

    private void checkPassword(String field, String password, Map<String, String> errors) {
        if (!validLength(password)) {
            errors.put(field, "Use 8 to 72 UTF-8 bytes.");
        }
    }

    private void rejectInvalid(Map<String, String> errors) {
        if (!errors.isEmpty()) {
            throw new AuthenticationException(AuthFailure.VALIDATION_FAILED, errors);
        }
    }
}
