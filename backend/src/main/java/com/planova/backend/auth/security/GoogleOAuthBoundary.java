package com.planova.backend.auth.security;

import com.planova.backend.auth.controller.GoogleOAuthCompletion;
import com.planova.backend.auth.exception.LoginThrottledException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.ServletException;
import java.io.IOException;
import java.util.Set;
import org.springframework.security.oauth2.client.web.DefaultOAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;
import org.springframework.web.filter.OncePerRequestFilter;

/** Registered only in the two-route OAuth chain. The callback is a cross-site GET, not an API POST. */
public final class GoogleOAuthBoundary extends OncePerRequestFilter {
    private final DefaultOAuth2AuthorizationRequestResolver resolver;
    private final GoogleAuthorizationRequests requests;
    private final GoogleOAuthCompletion completion;
    private final LoginRateLimiter limits;
    private final OriginPolicy origins;

    public GoogleOAuthBoundary(DefaultOAuth2AuthorizationRequestResolver resolver, GoogleAuthorizationRequests requests,
                               GoogleOAuthCompletion completion, LoginRateLimiter limits, OriginPolicy origins) {
        this.resolver = resolver;
        this.requests = requests;
        this.completion = completion;
        this.limits = limits;
        this.origins = origins;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        response.setHeader("Cache-Control", "no-store");
        response.setHeader("Referrer-Policy", "no-referrer");
        if (!"GET".equals(request.getMethod()) || !origins.googleTransportAllowed(request)) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        boolean starting = GoogleAuthorizationRequests.START.equals(request.getRequestURI());
        try {
            if (starting) {
                start(request, response);
                return;
            }
            limits.checkGooglePeer(request.getRemoteAddr());
            if (!GoogleAuthorizationRequests.CALLBACK.equals(request.getRequestURI())
                    || !single(request, "state") || single(request, "code") == single(request, "error")
                    || request.getParameterMap().values().stream().anyMatch(values -> values.length != 1)
                    || (request.getParameter("code") != null && request.getParameter("error") != null)) {
                requests.removeAuthorizationRequest(request, response);
                completion.finish(request, response, "authentication_failed");
                return;
            }
            chain.doFilter(request, response);
        } catch (LoginThrottledException limited) {
            if (!starting) {
                requests.removeAuthorizationRequest(request, response);
            }
            completion.limited(request, response, limited);
        }
    }

    private boolean single(HttpServletRequest request, String name) {
        String[] values = request.getParameterValues(name);
        return values != null && values.length == 1 && !values[0].isBlank();
    }

    private void start(HttpServletRequest request, HttpServletResponse response) {
        String site = request.getHeader("Sec-Fetch-Site");
        String popup = request.getParameter("popup");
        if ((site != null && !Set.of("same-origin", "same-site", "none").contains(site))
                || request.getParameterMap().keySet().stream().anyMatch(key -> !"popup".equals(key))
                || (popup != null && (!single(request, "popup") || !popup.matches("[a-f0-9]{32}")))) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }
        request.setAttribute(GoogleAuthorizationRequests.POPUP, popup);
        limits.checkAuthorizationStart(request.getRemoteAddr());
        OAuth2AuthorizationRequest authorization = resolver.resolve(request, "google");
        if (authorization == null || !"S256".equals(authorization.getAdditionalParameters().get("code_challenge_method"))
                || !authorization.getAdditionalParameters().containsKey("nonce")) {
            completion.finish(request, response, "authentication_failed");
            return;
        }
        requests.saveAuthorizationRequest(authorization, request, response);
        response.setStatus(HttpServletResponse.SC_FOUND);
        response.setHeader("Location", authorization.getAuthorizationRequestUri());
    }
}
