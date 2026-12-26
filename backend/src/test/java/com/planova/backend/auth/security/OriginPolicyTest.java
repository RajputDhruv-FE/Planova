package com.planova.backend.auth.security;

import com.planova.backend.auth.exception.AuthFailure;
import com.planova.backend.auth.exception.AuthenticationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class OriginPolicyTest {
    private static final String ORIGIN = "http://localhost:5173";

    private OriginPolicy policy(String... profiles) {
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles(profiles);
        return new OriginPolicy(environment);
    }

    private MockHttpServletRequest request(String origin) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setServerName("localhost");
        request.setRemoteAddr("127.0.0.1");
        request.addHeader("Origin", origin);
        return request;
    }

    private void denied(OriginPolicy policy, MockHttpServletRequest request) {
        AuthenticationException error = assertThrows(AuthenticationException.class,
                () -> policy.requireAllowed(request));
        assertEquals(AuthFailure.ORIGIN_DENIED, error.getFailure());
    }

    @ParameterizedTest
    @ValueSource(strings = {"dev", "local", "test"})
    void acceptsLoopbackViteProxy(String profile) {
        OriginPolicy policy = policy(profile);
        MockHttpServletRequest request = request(ORIGIN);
        policy.requireAllowed(request);
        request.setRemoteAddr("::1");
        policy.requireAllowed(request);
        request.setRemoteAddr("0:0:0:0:0:0:0:1");
        policy.requireAllowed(request);
    }

    @Test
    void rejectsHttpOutsideExplicitDevelopmentProfiles() {
        denied(policy(), request(ORIGIN));
        denied(policy("prod"), request(ORIGIN));
        denied(policy("dev", "prod"), request(ORIGIN));
    }

    @Test
    void rejectsRemotePeerAndUnexpectedHost() {
        MockHttpServletRequest remote = request(ORIGIN);
        remote.setRemoteAddr("192.0.2.1");
        remote.addHeader("X-Forwarded-For", "127.0.0.1");
        denied(policy("dev"), remote);
        MockHttpServletRequest otherHost = request(ORIGIN);
        otherHost.setServerName("example.invalid");
        denied(policy("dev"), otherHost);
    }

    @Test
    void requiresExactlyOneAllowedOrigin() {
        OriginPolicy policy = policy("dev");
        MockHttpServletRequest request = request(ORIGIN);
        request.addHeader("Origin", ORIGIN);
        denied(policy, request);
        request.removeHeader("Origin");
        denied(policy, request);
        denied(policy, request("http://localhost:9999"));
        denied(policy, request("http://example.invalid:5173"));
        denied(policy, request("https://localhost:5173"));
    }

    @Test
    void secureTransportStillRequiresHttpsOrigin() {
        MockHttpServletRequest secure = request("https://localhost:5173");
        secure.setSecure(true);
        policy("dev").requireAllowed(secure);
        MockHttpServletRequest mixed = request(ORIGIN);
        mixed.setSecure(true);
        denied(policy("dev"), mixed);
    }
}
