package com.planova.backend.auth.security;

import com.planova.backend.auth.exception.LoginThrottledException;
import jakarta.servlet.http.Cookie;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class GoogleAuthorizationRequestsTest {
    private final AtomicLong clock = new AtomicLong();
    private final GoogleAuthorizationRequests store = new GoogleAuthorizationRequests(new RefreshTokens(), clock::get, 2);

    private Cookie issue(String state) {
        MockHttpServletResponse response = new MockHttpServletResponse();
        store.saveAuthorizationRequest(OAuth2AuthorizationRequest.authorizationCode()
                .authorizationUri("https://example.invalid").clientId("offline").state(state).build(),
                new MockHttpServletRequest(), response);
        return response.getCookies()[0];
    }

    private OAuth2AuthorizationRequest consume(String state, Cookie... cookies) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setParameter("state", state);
        request.setCookies(cookies);
        return store.removeAuthorizationRequest(request, new MockHttpServletResponse());
    }

    @Test
    void capacityExpiryAndIsolation() {
        Cookie first = issue("one");
        Cookie second = issue("two");
        assertEquals(300, assertThrows(LoginThrottledException.class, () -> issue("three")).getRetryAfterSeconds());
        assertNull(consume("one", second));
        assertNull(consume("one", first, first));
        clock.set(TimeUnit.MINUTES.toNanos(5) - 1);
        assertNotNull(consume("one", first, second));
        clock.incrementAndGet();
        assertNull(consume("two", second));
        issue("three");
        issue("four");
        clock.addAndGet(TimeUnit.MINUTES.toNanos(5));
        issue("five");
    }

    @Test
    void concurrentCallbacksHaveOneWinner() {
        Cookie binding = issue("attempt");
        assertEquals(1, IntStream.range(0, 32).parallel()
                .filter(index -> consume("attempt", binding) != null).count());
    }
}
