package com.planova.backend.auth.security;

import com.planova.backend.auth.entity.IdentityProvider;
import com.planova.backend.auth.exception.AuthFailure;
import com.planova.backend.auth.exception.AuthenticationException;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;

public final class GoogleTokenVerifier {
    private static final Set<String> ISSUERS = Set.of("accounts.google.com", "https://accounts.google.com");
    private final String clientId;
    private final JwtDecoder decoder;

    public GoogleTokenVerifier(String clientId, JwtDecoder decoder) {
        this.clientId = clientId;
        this.decoder = decoder;
    }

    public VerifiedIdentity verify(String raw, String nonce) {
        if (raw.length() > 16384 || raw.isBlank()) {
            throw invalid();
        }
        Jwt jwt;
        try {
            jwt = decoder.decode(raw);
        } catch (BadJwtException | IllegalArgumentException exception) {
            throw invalid();
        } catch (JwtException exception) {
            throw new AuthenticationException(AuthFailure.GOOGLE_AUTH_UNAVAILABLE);
        }

        Instant now = Instant.now();
        String subject = text(jwt, "sub");
        String email = text(jwt, "email").strip().toLowerCase(Locale.ROOT);
        if (!ISSUERS.contains(text(jwt, "iss")) || !List.of(clientId).equals(jwt.getAudience())
                || (jwt.hasClaim("azp") && !clientId.equals(text(jwt, "azp")))
                || jwt.getExpiresAt() == null || !jwt.getExpiresAt().isAfter(now)
                || jwt.getIssuedAt() == null || jwt.getIssuedAt().isAfter(now.plusSeconds(60))
                || !jwt.getIssuedAt().isBefore(jwt.getExpiresAt())
                || subject.isBlank() || subject.length() > 255 || subject.indexOf(0) >= 0
                || !nonce.equals(text(jwt, "nonce")) || !Boolean.TRUE.equals(jwt.getClaims().get("email_verified"))
                || email.isBlank() || email.indexOf(0) >= 0) {
            throw invalid();
        }
        boolean eligible = email.endsWith("@gmail.com") || !text(jwt, "hd").isBlank();
        return new VerifiedIdentity(IdentityProvider.GOOGLE, subject, email, text(jwt, "name"), eligible);
    }

    private String text(Jwt jwt, String key) {
        Object value = jwt.getClaims().get(key);
        return value instanceof String text ? text : "";
    }

    private AuthenticationException invalid() {
        return new AuthenticationException(AuthFailure.INVALID_GOOGLE_CREDENTIAL);
    }
}
