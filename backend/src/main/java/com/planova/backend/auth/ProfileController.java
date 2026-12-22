package com.planova.backend.auth;

import jakarta.servlet.http.HttpServletRequest;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.web.bind.annotation.*;
import tools.jackson.databind.JsonNode;

@RestController
@RequestMapping("/api/v1/auth")
class ProfileController {
    private final AccessTokens tokens;
    private final ProfileService profiles;

    ProfileController(AccessTokens tokens, ProfileService profiles) {
        this.tokens = tokens;
        this.profiles = profiles;
    }

    record Rename(JsonNode name, JsonNode version) {}
    record PasswordChange(JsonNode currentPassword, JsonNode newPassword) {
        @Override public String toString() { return "PasswordChange[redacted]"; }
    }

    private static class Unauthorized extends RuntimeException {}

    // Run before body binding. Only the signed subject selects the account.
    @ModelAttribute
    void authenticate(HttpServletRequest request) {
        var headers = Collections.list(request.getHeaders(HttpHeaders.AUTHORIZATION));
        if (headers.size() != 1 || !headers.getFirst().regionMatches(true, 0, "Bearer ", 0, 7))
            throw new Unauthorized();
        String value = headers.getFirst().substring(7);
        if (value.isBlank()) throw new Unauthorized();
        try {
            request.setAttribute("authenticatedUserId", Long.parseLong(tokens.verify(value).getSubject()));
        } catch (JwtException | IllegalArgumentException ex) {
            throw new Unauthorized();
        }
    }

    @GetMapping("/me")
    ResponseEntity<?> me(@RequestAttribute("authenticatedUserId") long id) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(profiles.find(id).orElseThrow(Unauthorized::new));
    }

    @PatchMapping(path = "/me", consumes = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<?> rename(@RequestAttribute("authenticatedUserId") long id, @RequestBody Rename body) {
        String name = AuthHttp.text(body.name()).strip();
        int size = name.codePointCount(0, name.length());
        var version = body.version();
        Map<String, String> errors = new TreeMap<>();
        if (size < 2 || size > 100) errors.put("name", "Use 2 to 100 characters.");
        if (version == null || !version.isIntegralNumber() || !version.canConvertToLong() || version.longValue() < 0)
            errors.put("version", "Supply the current profile version.");
        if (!errors.isEmpty()) return invalid(errors);
        var updated = profiles.rename(id, name, version.longValue());
        if (updated.isEmpty())
            return AuthHttp.problem(409, "STALE_PROFILE", "Reload the profile before editing.", Map.of());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(updated.get());
    }

    @PostMapping(path = "/change-password", consumes = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<?> change(@RequestAttribute("authenticatedUserId") long id,
                             @RequestBody PasswordChange body, HttpServletRequest request) {
        String current = AuthHttp.text(body.currentPassword());
        String replacement = AuthHttp.text(body.newPassword());
        Map<String, String> errors = new TreeMap<>();
        for (var field : Map.of("currentPassword", current, "newPassword", replacement).entrySet()) {
            int length = field.getValue().getBytes(StandardCharsets.UTF_8).length;
            if (length < 8 || length > 72) errors.put(field.getKey(), "Use 8 to 72 UTF-8 bytes.");
        }
        if (!errors.isEmpty()) return invalid(errors);
        if (!profiles.changePassword(id, current, replacement))
            return AuthHttp.problem(422, "CURRENT_PASSWORD_INVALID", "Check the current password.", Map.of());
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore())
                .header(HttpHeaders.SET_COOKIE, SessionController.expiredCookie(request)).build();
    }

    private ResponseEntity<?> invalid(Map<String, String> errors) {
        return AuthHttp.problem(422, "VALIDATION_FAILED", "Check the supplied fields.", errors);
    }

    @ExceptionHandler(Unauthorized.class)
    ResponseEntity<?> unauthorized() {
        var problem = AuthHttp.problem(401, "INVALID_ACCESS_TOKEN", "Valid bearer token required.", Map.of());
        return ResponseEntity.status(401).headers(problem.getHeaders())
                .header(HttpHeaders.WWW_AUTHENTICATE, "Bearer").body(problem.getBody());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<?> malformed() {
        return AuthHttp.malformed();
    }
}
