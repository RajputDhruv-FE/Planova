package com.planova.backend.invitation.security;

import com.planova.backend.invitation.exception.InvitationException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PreviewLimiterTest {
    @Test
    void limitsByPeerInRollingWindowAndDoesNotExtendOnRejection() {
        AtomicLong clock = new AtomicLong();
        PreviewLimiter limiter = new PreviewLimiter(clock::get);
        for (int index = 0; index < 60; index++) {
            limiter.check("first");
        }
        limiter.check("second");
        clock.set(TimeUnit.MINUTES.toNanos(5) - 1);
        InvitationException failure = assertThrows(InvitationException.class, () -> limiter.check("first"));
        assertEquals(429, failure.getStatus());
        assertEquals(1, failure.getRetryAfter());
        clock.incrementAndGet();
        limiter.check("first");
    }
}
