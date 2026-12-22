package com.planova.backend.auth.controller;

import com.planova.backend.auth.dto.request.LoginRequest;
import com.planova.backend.auth.dto.response.AuthenticationResponse;
import com.planova.backend.auth.security.AccessTokens;
import com.planova.backend.auth.security.OriginPolicy;
import com.planova.backend.auth.service.SessionService;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Duration;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class SessionController {
    private final SessionService sessions;
    private final OriginPolicy origins;

    @Autowired
    public SessionController(SessionService sessions, OriginPolicy origins) {
        this.sessions = sessions;
        this.origins = origins;
    }

    @PostMapping(path = "/login", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<AuthenticationResponse> login(@RequestBody LoginRequest login, HttpServletRequest request) {
        origins.requireAllowed(request);
        return respond(sessions.login(RequestFields.text(login.getEmail()),
                RequestFields.text(login.getPassword())), request);
    }

    @PostMapping("/refresh")
    public ResponseEntity<AuthenticationResponse> refresh(HttpServletRequest request) {
        origins.requireAllowed(request);
        return respond(sessions.rotate(RefreshCookie.read(request)), request);
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletRequest request) {
        origins.requireAllowed(request);
        sessions.logout(RefreshCookie.read(request));
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore())
                .header(HttpHeaders.SET_COOKIE, RefreshCookie.expire(request)).build();
    }

    private ResponseEntity<AuthenticationResponse> respond(SessionService.Session session, HttpServletRequest request) {
        Duration remaining = Duration.between(Instant.now(), session.expires());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .header(HttpHeaders.SET_COOKIE, RefreshCookie.write(request, session.refresh(), remaining))
                .body(new AuthenticationResponse(session.access(), "Bearer", AccessTokens.TTL));
    }
}
