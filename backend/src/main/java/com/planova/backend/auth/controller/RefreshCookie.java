package com.planova.backend.auth.controller;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Duration;
import org.springframework.http.ResponseCookie;

final class RefreshCookie {
    private static final String NAME = "planova_refresh";

    private RefreshCookie() {
    }

    static String read(HttpServletRequest request) {
        String token = null;
        if (request.getCookies() != null) {
            for (Cookie cookie : request.getCookies()) {
                if (NAME.equals(cookie.getName())) {
                    if (token != null) {
                        return null;
                    }
                    token = cookie.getValue();
                }
            }
        }
        return token;
    }

    static String expire(HttpServletRequest request) {
        return write(request, "", Duration.ZERO);
    }

    static String write(HttpServletRequest request, String token, Duration lifetime) {
        return ResponseCookie.from(NAME, token).path("/api/v1/auth")
                .httpOnly(true).secure(request.isSecure()).sameSite("Strict")
                .maxAge(lifetime).build().toString();
    }
}
