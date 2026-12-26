package com.planova.backend.auth.security;

import com.planova.backend.auth.entity.IdentityProvider;
import com.planova.backend.auth.exception.AuthFailure;
import com.planova.backend.auth.exception.AuthenticationException;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;

public final class GoogleTokenVerifier {
    private static final Set<String> ISSUERS = Set.of("accounts.google.com", "https://accounts.google.com");
    private final String clientId;

    public GoogleTokenVerifier(String clientId) {
        this.clientId = clientId;
    }

    // Signature, issuer, audience and hashed nonce are checked by Spring's OIDC provider first.
    public VerifiedIdentity verify(OidcIdToken jwt) {
        Instant now = Instant.now();
        String subject = text(jwt, "sub");
        String email = text(jwt, "email").strip().toLowerCase(Locale.ROOT);
        if (!ISSUERS.contains(String.valueOf(jwt.getClaims().get("iss"))) || !List.of(clientId).equals(jwt.getAudience())
                || (jwt.hasClaim("azp") && !clientId.equals(text(jwt, "azp")))
                || jwt.getExpiresAt() == null || !jwt.getExpiresAt().isAfter(now)
                || jwt.getIssuedAt() == null || jwt.getIssuedAt().isAfter(now.plusSeconds(60))
                || !jwt.getIssuedAt().isBefore(jwt.getExpiresAt())
                || subject.isBlank() || subject.length() > 255 || subject.indexOf(0) >= 0
                || text(jwt, "nonce").isBlank() || !Boolean.TRUE.equals(jwt.getClaims().get("email_verified"))
                || email.isBlank() || email.indexOf(0) >= 0) {
            throw invalid();
        }
        boolean eligible = email.endsWith("@gmail.com") || !text(jwt, "hd").isBlank();
        return new VerifiedIdentity(IdentityProvider.GOOGLE, subject, email, text(jwt, "name"), eligible);
    }

    private String text(OidcIdToken jwt, String key) {
        Object value = jwt.getClaims().get(key);
        return value instanceof String text ? text : "";
    }

    private AuthenticationException invalid() {
        return new AuthenticationException(AuthFailure.INVALID_GOOGLE_CREDENTIAL);
    }
}
