package com.planova.backend.auth.security;

import com.planova.backend.auth.exception.AuthFailure;
import com.planova.backend.auth.exception.AuthenticationException;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

@Component
public class OriginPolicy {
    private static final Set<String> LOOPBACK = Set.of("127.0.0.1", "::1", "0:0:0:0:0:0:0:1");
    private static final Set<String> LOCAL_ORIGINS = Set.of("http://127.0.0.1:18082",
            "http://localhost:5173", "http://localhost:5174", "http://localhost:8080");
    private static final Set<String> HTTP_PROFILES = Set.of("dev", "local", "test");
    private final boolean loopbackHttpEnabled;

    @Autowired
    public OriginPolicy(Environment environment) {
        String[] profiles = environment.getActiveProfiles();
        loopbackHttpEnabled = profiles.length == 1 && HTTP_PROFILES.contains(profiles[0]);
    }

    public void requireAllowed(HttpServletRequest request) {
        List<String> origins = Collections.list(request.getHeaders("Origin"));
        if (origins.size() != 1 || !allowed(request, origins.getFirst())) {
            throw new AuthenticationException(AuthFailure.ORIGIN_DENIED);
        }
    }

    public boolean googleTransportAllowed(HttpServletRequest request) {
        return "localhost".equals(request.getServerName()) && request.getServerPort() == 8080
                && loopbackHttpEnabled && LOOPBACK.contains(request.getRemoteAddr()) && !request.isSecure();
    }

    private boolean allowed(HttpServletRequest request, String origin) {
        if (request.isSecure()) {
            return origin.equals("https://localhost:5173");
        }
        return loopbackHttpEnabled && LOOPBACK.contains(request.getRemoteAddr())
                && Set.of("localhost", "127.0.0.1").contains(request.getServerName())
                && LOCAL_ORIGINS.contains(origin);
    }
}
