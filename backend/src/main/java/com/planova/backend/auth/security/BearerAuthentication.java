package com.planova.backend.auth.security;

import com.planova.backend.auth.exception.AuthFailure;
import com.planova.backend.auth.exception.AuthenticationException;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Collections;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Component;

@Component
public class BearerAuthentication {
    private final AccessTokens tokens;

    @Autowired
    public BearerAuthentication(AccessTokens tokens) {
        this.tokens = tokens;
    }

    public VerifiedUser authenticate(HttpServletRequest request) {
        List<String> headers = Collections.list(request.getHeaders(HttpHeaders.AUTHORIZATION));
        if (headers.size() != 1 || !headers.getFirst().regionMatches(true, 0, "Bearer ", 0, 7)) {
            throw new AuthenticationException(AuthFailure.INVALID_ACCESS_TOKEN);
        }
        String value = headers.getFirst().substring(7);
        if (value.isBlank()) {
            throw new AuthenticationException(AuthFailure.INVALID_ACCESS_TOKEN);
        }
        try {
            return new VerifiedUser(Long.parseLong(tokens.verify(value).getSubject()));
        } catch (JwtException | IllegalArgumentException ex) {
            throw new AuthenticationException(AuthFailure.INVALID_ACCESS_TOKEN);
        }
    }
}
