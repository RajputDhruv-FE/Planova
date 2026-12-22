package com.planova.backend.auth;

import jakarta.validation.Validator;
import jakarta.validation.constraints.Email;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.*;
import tools.jackson.databind.JsonNode;

@RestController
class RegistrationController {
    record Registration(JsonNode name, JsonNode email, JsonNode password) {
        @Override public String toString() { return "Registration[redacted]"; }
    }

    private record Address(@Email String email) {}

    private final RegistrationService service;
    private final Validator validator;

    RegistrationController(RegistrationService service, Validator validator) {
        this.service = service;
        this.validator = validator;
    }

    @PostMapping(path = "/api/v1/auth/register", consumes = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<?> register(@RequestBody Registration request) {
        String name = AuthHttp.text(request.name()).strip();
        String email = AuthHttp.text(request.email()).strip().toLowerCase(Locale.ROOT);
        String password = AuthHttp.text(request.password());
        Map<String, String> errors = new TreeMap<>();
        int length = name.codePointCount(0, name.length());
        if (length < 2 || length > 100)
            errors.put("name", "Use 2 to 100 characters.");
        if (email.isEmpty() || email.length() > 254 || !validator.validate(new Address(email)).isEmpty())
            errors.put("email", "Enter a valid email address of at most 254 characters.");
        int bytes = password.getBytes(StandardCharsets.UTF_8).length;
        if (bytes < 8 || bytes > 72)
            errors.put("password", "Use 8 to 72 UTF-8 bytes.");
        if (!errors.isEmpty())
            return AuthHttp.problem(422, "VALIDATION_FAILED", "Check the supplied fields.", errors);

        var profile = service.register(name, email, password);
        if (profile.isEmpty())
            return AuthHttp.problem(409, "EMAIL_EXISTS", "Email already registered.", Map.of("email", "Already registered."));
        return ResponseEntity.status(201).body(profile.get());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<ProblemDetail> malformed() {
        return AuthHttp.malformed();
    }
}
