package com.planova.backend.auth.exception;

import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice(basePackages = "com.planova.backend.auth")
public class AuthenticationAdvice {
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ProblemDetail> malformed() {
        return problem(400, "MALFORMED_REQUEST", "Expected a JSON object.", Map.of());
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ProblemDetail> handle(AuthenticationException exception) {
        String code = exception.getFailure().name();
        return switch (exception.getFailure()) {
            case INVALID_AUTH_CHALLENGE -> problem(401, code, "Request a new sign-in challenge.", Map.of());
            case INVALID_GOOGLE_CREDENTIAL -> problem(401, code, "Invalid Google credential.", Map.of());
            case GOOGLE_AUTH_UNAVAILABLE -> problem(503, code, "Google sign-in is unavailable.", Map.of());
            case ACCOUNT_LINK_REQUIRED -> problem(409, code, "Use your existing sign-in method.", Map.of());
            case GOOGLE_PROFILE_INCOMPLETE -> problem(422, code, "Google profile is not eligible.", Map.of());
            case EMAIL_EXISTS -> problem(409, code, "Email already registered.", Map.of("email", "Already registered."));
            case PASSWORD_AUTH_UNAVAILABLE -> problem(422, code, "Password sign-in is unavailable.", Map.of());
            case INVALID_CREDENTIALS -> problem(401, code, "Invalid credentials.", Map.of());
            case INVALID_ACCESS_TOKEN -> problem(401, code, "Valid bearer token required.", Map.of());
            case CURRENT_PASSWORD_INVALID -> problem(422, code, "Check the current password.", Map.of());
            case STALE_PROFILE -> problem(409, code, "Reload the profile before editing.", Map.of());
            case ORIGIN_DENIED -> problem(403, code, "Request origin denied.", Map.of());
            case VALIDATION_FAILED -> problem(422, code, "Check the supplied fields.", exception.getFields());
        };
    }

    @ExceptionHandler(LoginThrottledException.class)
    public ResponseEntity<ProblemDetail> throttled(LoginThrottledException exception) {
        return problem(429, exception.getMessage(), "Too many attempts. Try again later.", Map.of(),
                ResponseEntity.status(429).header(HttpHeaders.RETRY_AFTER, Long.toString(exception.getRetryAfterSeconds()))
                        .header(HttpHeaders.CACHE_CONTROL, "no-store"));
    }

    private ResponseEntity<ProblemDetail> problem(int status, String code, String detail, Map<String, String> fields) {
        return problem(status, code, detail, fields, ResponseEntity.status(status));
    }

    private ResponseEntity<ProblemDetail> problem(int status, String code, String detail, Map<String, String> fields,
            ResponseEntity.BodyBuilder response) {
        ProblemDetail body = ProblemDetail.forStatusAndDetail(HttpStatusCode.valueOf(status), detail);
        body.setProperty("code", code);
        body.setProperty("fieldErrors", fields);
        body.setProperty("traceId", UUID.randomUUID().toString());
        response.contentType(MediaType.APPLICATION_PROBLEM_JSON);
        if (AuthFailure.INVALID_ACCESS_TOKEN.name().equals(code)) {
            response.header(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        }
        return response.body(body);
    }
}
