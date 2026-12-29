package com.planova.backend.invitation.exception;

import com.planova.backend.auth.exception.AuthenticationAdvice;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice(basePackages = "com.planova.backend.invitation.controller")
public class InvitationAdvice extends AuthenticationAdvice {
    @ExceptionHandler({MissingServletRequestParameterException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<ProblemDetail> malformedParameter() {
        return failure(new InvitationException(400, "MALFORMED_REQUEST", "Check path and query parameters."));
    }

    @ExceptionHandler(InvitationException.class)
    public ResponseEntity<ProblemDetail> failure(InvitationException failure) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatusCode.valueOf(failure.getStatus()),
                failure.getMessage());
        problem.setProperty("code", failure.getCode());
        problem.setProperty("fieldErrors", Map.of());
        problem.setProperty("traceId", UUID.randomUUID().toString());
        ResponseEntity.BodyBuilder response = ResponseEntity.status(failure.getStatus());
        if (failure.getRetryAfter() > 0) {
            response.header("Retry-After", Long.toString(failure.getRetryAfter()));
        }
        return response.contentType(MediaType.APPLICATION_PROBLEM_JSON).body(problem);
    }
}
