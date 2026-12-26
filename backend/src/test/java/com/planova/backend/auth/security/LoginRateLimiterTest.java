package com.planova.backend.auth.security;

import com.planova.backend.auth.exception.LoginThrottledException;
import com.planova.backend.auth.validation.AuthenticationValidator;
import jakarta.validation.Validator;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;

class LoginRateLimiterTest {
    private final AtomicLong time = new AtomicLong();
    private final LoginRateLimiter limiter = new LoginRateLimiter(
            new AuthenticationValidator(mock(Validator.class)), time::get);

    @Test
    void rollingWindowReleasesOnlyExpiredAttempts() {
        limiter.check("first", " Example@Example.invalid ");
        time.set(TimeUnit.SECONDS.toNanos(30));
        for (int i = 0; i < 9; i++) {
            limiter.check("second", "example@example.invalid");
        }
        assertEquals(270, blocked("third", "example@example.invalid"));
        time.set(TimeUnit.MINUTES.toNanos(5) - 1);
        assertEquals(1, blocked("third", "example@example.invalid"));
        time.incrementAndGet();
        limiter.check("third", "example@example.invalid");
        assertEquals(30, blocked("third", "example@example.invalid"));
    }

    @Test
    void peerLimitAppliesAcrossAccountsAndDoesNotChargeRejectedAccounts() {
        for (int i = 0; i < 60; i++) {
            limiter.check("peer", "account" + i);
        }
        assertEquals(300, blocked("peer", "other"));
        for (int i = 0; i < 10; i++) {
            limiter.check("another", "other");
        }
        assertEquals(300, blocked("another", "other"));
    }

    @Test
    void googleAndPasswordShareBudgetsAndAuthorizationStartsAreIndependent() {
        for (int index = 0; index < 60; index++) {
            limiter.checkAuthorizationStart("peer");
        }
        assertEquals("OAUTH_START_LIMITED", assertThrows(LoginThrottledException.class,
                () -> limiter.checkAuthorizationStart("peer")).getMessage());
        for (int index = 0; index < 9; index++) {
            limiter.checkGooglePeer("peer");
            limiter.checkVerifiedAccount("user@example.invalid");
        }
        limiter.check("peer", "USER@example.invalid");
        assertEquals(300, blocked("another", "user@example.invalid"));
        for (int index = 0; index < 50; index++) {
            limiter.checkGooglePeer("peer");
        }
        assertEquals(300, blocked("peer", "other"));
    }

    @Test
    void concurrentAttemptsCannotExceedAccountLimit() {
        long admitted = IntStream.range(0, 100).parallel().filter(index -> {
            try {
                limiter.check("peer" + index, "same");
                return true;
            } catch (LoginThrottledException exception) {
                return false;
            }
        }).count();
        assertEquals(10, admitted);
    }

    @Test
    void fullMapsKeepLiveKeysAndRecoverSpaceAfterExpiry() {
        for (int i = 0; i < 10_000; i++) {
            limiter.check("peer" + i, "account" + i);
        }
        assertEquals(300, blocked("new", "account0"));
        assertEquals(300, blocked("peer0", "new"));
        time.set(TimeUnit.SECONDS.toNanos(10));
        limiter.check("peer0", "account0");
        time.set(TimeUnit.MINUTES.toNanos(5));
        limiter.check("new", "new");
        for (int i = 0; i < 9; i++) {
            limiter.check("peer0", "account0");
        }
        assertEquals(10, blocked("peer0", "account0"));
    }

    private long blocked(String peer, String account) {
        return assertThrows(LoginThrottledException.class, () -> limiter.check(peer, account))
                .getRetryAfterSeconds();
    }
}
