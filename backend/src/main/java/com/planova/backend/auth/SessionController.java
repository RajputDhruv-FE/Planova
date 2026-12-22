package com.planova.backend.auth;

import jakarta.servlet.http.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import org.springframework.core.env.Environment;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.*;
import tools.jackson.databind.JsonNode;

@RestController
@RequestMapping("/api/v1/auth")
class SessionController {
    private static final String COOKIE = "planova_refresh";
    private static final Set<String> LOOPBACK = Set.of("127.0.0.1", "::1", "0:0:0:0:0:0:0:1");
    private final SessionService sessions;
    private final boolean local;

    SessionController(SessionService sessions, Environment environment) {
        this.sessions = sessions;
        local = environment.matchesProfiles("local", "test");
    }

    record Login(JsonNode email, JsonNode password) {
        @Override public String toString() { return "Login[redacted]"; }
    }

    @PostMapping(path = "/login", consumes = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<?> login(@RequestBody Login login, HttpServletRequest request) {
        if (!allowed(request)) return forbidden();
        String email = AuthHttp.text(login.email()).strip().toLowerCase(Locale.ROOT);
        String password = AuthHttp.text(login.password());
        int length = password.getBytes(StandardCharsets.UTF_8).length;
        if (email.isEmpty() || email.length() > 254 || length < 8 || length > 72)
            return rejected();
        return respond(sessions.login(email, password), request);
    }

    @PostMapping("/refresh")
    ResponseEntity<?> refresh(HttpServletRequest request) {
        if (!allowed(request)) return forbidden();
        return respond(sessions.rotate(refreshToken(request)), request);
    }

    @PostMapping("/logout")
    ResponseEntity<?> logout(HttpServletRequest request) {
        if (!allowed(request)) return forbidden();
        sessions.logout(refreshToken(request));
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore())
                .header(HttpHeaders.SET_COOKIE, expiredCookie(request)).build();
    }

    static String expiredCookie(HttpServletRequest request) {
        return ResponseCookie.from(COOKIE, "").path("/api/v1/auth").httpOnly(true)
                .secure(request.isSecure()).sameSite("Strict").maxAge(0).build().toString();
    }

    private String refreshToken(HttpServletRequest request) {
        String token = null;
        if (request.getCookies() != null) {
            for (Cookie cookie : request.getCookies()) {
                if (COOKIE.equals(cookie.getName())) {
                    if (token != null) return null;
                    token = cookie.getValue();
                }
            }
        }
        return token;
    }

    private boolean allowed(HttpServletRequest request) {
        var origins = Collections.list(request.getHeaders("Origin"));
        if (origins.size() != 1) return false;
        String origin = origins.getFirst();
        if (request.isSecure()) return origin.equals("https://localhost:5173");
        return local && LOOPBACK.contains(request.getRemoteAddr())
                && Set.of("localhost", "127.0.0.1").contains(request.getServerName())
                && Set.of("http://127.0.0.1:18082", "http://localhost:5173",
                          "http://localhost:5174", "http://localhost:8080").contains(origin);
    }

    private ResponseEntity<?> respond(Optional<SessionService.Session> result, HttpServletRequest request) {
        if (result.isEmpty()) return rejected();
        var session = result.get();
        var cookie = ResponseCookie.from(COOKIE, session.refresh()).path("/api/v1/auth")
                .httpOnly(true).secure(request.isSecure()).sameSite("Strict")
                .maxAge(Duration.between(Instant.now(), session.expires())).build();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(Map.of("accessToken", session.access(), "tokenType", "Bearer", "expiresIn", AccessTokens.TTL));
    }

    private ResponseEntity<?> forbidden() {
        return AuthHttp.problem(403, "ORIGIN_DENIED", "Request origin denied.", Map.of());
    }

    private ResponseEntity<?> rejected() {
        return AuthHttp.problem(401, "INVALID_CREDENTIALS", "Invalid credentials.", Map.of());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<ProblemDetail> malformed() {
        return AuthHttp.malformed();
    }
}
