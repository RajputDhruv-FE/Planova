package com.planova.backend.auth.controller;

import com.planova.backend.auth.exception.AuthenticationException;
import com.planova.backend.auth.exception.LoginThrottledException;
import com.planova.backend.auth.security.GoogleAuthorizationRequests;
import com.planova.backend.auth.security.GoogleTokenVerifier;
import com.planova.backend.auth.security.VerifiedIdentity;
import com.planova.backend.auth.service.ExternalIdentityService;
import com.planova.backend.auth.service.SessionService.Session;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Duration;
import java.time.Instant;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;

public final class GoogleOAuthCompletion {
    private static final String FRONTEND = "http://localhost:5173/auth/callback";
    private final GoogleTokenVerifier verifier;
    private final ExternalIdentityService identities;

    public GoogleOAuthCompletion(String clientId, ExternalIdentityService identities) {
        verifier = new GoogleTokenVerifier(clientId);
        this.identities = identities;
    }

    public void success(HttpServletRequest request, HttpServletResponse response, Authentication authentication) {
        SecurityContextHolder.clearContext();
        if (!(authentication.getPrincipal() instanceof OidcUser user)) {
            finish(request, response, "authentication_failed");
            return;
        }
        try {
            VerifiedIdentity identity = verifier.verify(user.getIdToken());
            Session session = identities.authenticate(identity);
            response.addHeader(HttpHeaders.SET_COOKIE, RefreshCookie.write(request, session.refresh(),
                    Duration.between(Instant.now(), session.expires())));
            finish(request, response, "success");
        } catch (AuthenticationException exception) {
            String outcome = switch (exception.getFailure()) {
                case ACCOUNT_LINK_REQUIRED -> "account_conflict";
                case GOOGLE_PROFILE_INCOMPLETE -> "profile_incomplete";
                default -> "authentication_failed";
            };
            finish(request, response, outcome);
        } catch (LoginThrottledException limited) {
            limited(request, response, limited);
        }
    }

    public void failure(HttpServletRequest request, HttpServletResponse response,
                        org.springframework.security.core.AuthenticationException failure) {
        String outcome = "authentication_failed";
        if (failure instanceof OAuth2AuthenticationException oauth) {
            outcome = switch (oauth.getError().getErrorCode()) {
                case "access_denied" -> "cancelled";
                case "authorization_request_not_found", "invalid_state_parameter" -> "expired";
                case "temporarily_unavailable", "server_error", "invalid_token_response" -> "provider_unavailable";
                default -> "authentication_failed";
            };
        }
        finish(request, response, outcome);
    }

    public void limited(HttpServletRequest request, HttpServletResponse response, LoginThrottledException limited) {
        response.setHeader(HttpHeaders.RETRY_AFTER, Long.toString(limited.getRetryAfterSeconds()));
        finish(request, response, "rate_limited");
    }

    public void finish(HttpServletRequest request, HttpServletResponse response, String result) {
        Object popup = request.getAttribute(GoogleAuthorizationRequests.POPUP);
        String destination = FRONTEND + "?result=" + result;
        if (popup instanceof String id && id.matches("[a-f0-9]{32}")) {
            destination += "&popup=" + id;
        }
        response.setStatus(HttpServletResponse.SC_SEE_OTHER);
        response.setHeader(HttpHeaders.LOCATION, destination);
    }
}
