package com.planova.backend.auth.security;

import com.planova.backend.auth.exception.LoginThrottledException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.LinkedHashMap;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.oauth2.client.web.AuthorizationRequestRepository;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;

public final class GoogleAuthorizationRequests implements AuthorizationRequestRepository<OAuth2AuthorizationRequest> {
    public static final String START = "/oauth2/authorization/google";
    public static final String CALLBACK = "/login/oauth2/code/google";
    public static final String POPUP = GoogleAuthorizationRequests.class.getName() + ".popup";
    private static final long TTL = TimeUnit.MINUTES.toNanos(5);
    private final LinkedHashMap<String, Pending> pending = new LinkedHashMap<>();
    private final RefreshTokens random;
    private final LongSupplier clock;
    private final int capacity;

    private record Pending(OAuth2AuthorizationRequest authorization, String bindingHash, String popup, long issued) {
        @Override
        public String toString() {
            return "Pending[redacted]";
        }
    }

    public GoogleAuthorizationRequests(RefreshTokens random) {
        this(random, System::nanoTime, 10_000);
    }

    GoogleAuthorizationRequests(RefreshTokens random, LongSupplier clock, int capacity) {
        this.random = random;
        this.clock = clock;
        this.capacity = capacity;
    }

    private void prune(long now) {
        while (!pending.isEmpty() && now - pending.firstEntry().getValue().issued() >= TTL) {
            pending.pollFirstEntry();
        }
    }

    private String cookieName(String state) {
        return "planova_o_" + RefreshTokens.hash(state).substring(0, 32);
    }

    private void cookie(HttpServletRequest request, HttpServletResponse response, String state, String value, int age) {
        response.addHeader(HttpHeaders.SET_COOKIE, ResponseCookie.from(cookieName(state), value)
                .httpOnly(true).secure(request.isSecure()).sameSite("Lax").path(CALLBACK).maxAge(age).build().toString());
    }

    @Override
    public synchronized void saveAuthorizationRequest(OAuth2AuthorizationRequest authorization,
                                                     HttpServletRequest request, HttpServletResponse response) {
        if (authorization == null) {
            removeAuthorizationRequest(request, response);
            return;
        }
        long now = clock.getAsLong();
        prune(now);
        if (pending.size() >= capacity) {
            long remaining = TTL - (now - pending.firstEntry().getValue().issued());
            throw new LoginThrottledException(Math.ceilDiv(remaining, TimeUnit.SECONDS.toNanos(1)), true);
        }
        String binding = random.generate();
        String state = authorization.getState();
        Pending entry = new Pending(authorization, RefreshTokens.hash(binding), (String) request.getAttribute(POPUP), now);
        if (pending.putIfAbsent(state, entry) != null) {
            throw new IllegalStateException("Duplicate authorization request");
        }
        cookie(request, response, state, binding, 300);
    }

    private Pending bound(HttpServletRequest request, String state) {
        prune(clock.getAsLong());
        if (state == null || state.length() > 256 || request.getCookies() == null
                || request.getParameterValues("state").length != 1) {
            return null;
        }
        Pending entry = pending.get(state);
        if (entry == null) {
            return null;
        }
        String name = cookieName(state);
        String binding = null;
        for (Cookie cookie : request.getCookies()) {
            if (name.equals(cookie.getName())) {
                if (binding != null) {
                    return null;
                }
                binding = cookie.getValue();
            }
        }
        return random.valid(binding) && entry.bindingHash().equals(RefreshTokens.hash(binding)) ? entry : null;
    }

    @Override
    public synchronized OAuth2AuthorizationRequest loadAuthorizationRequest(HttpServletRequest request) {
        Pending entry = bound(request, request.getParameter("state"));
        return entry == null ? null : entry.authorization();
    }

    @Override
    public synchronized OAuth2AuthorizationRequest removeAuthorizationRequest(HttpServletRequest request,
                                                                              HttpServletResponse response) {
        String state = request.getParameter("state");
        Pending entry = bound(request, state);
        if (entry == null) {
            return null;
        }
        pending.remove(state);
        cookie(request, response, state, "", 0);
        request.setAttribute(POPUP, entry.popup());
        return entry.authorization();
    }
}
