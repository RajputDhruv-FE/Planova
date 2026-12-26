package com.planova.backend.auth.security;

import com.planova.backend.auth.exception.AuthenticationException;
import com.planova.backend.auth.exception.LoginThrottledException;
import com.planova.backend.auth.security.GoogleChallengeStore.Challenge;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class GoogleChallengeTest {
    private final AtomicLong clock = new AtomicLong();
    private final GoogleChallengeStore store = new GoogleChallengeStore(new RefreshTokens(), clock::get, 2);

    @Test
    void browserBindingExpiryAndCapacity() {
        Challenge first = store.create();
        Challenge second = store.create();
        assertNotEquals(first.nonce(), second.nonce());
        assertEquals(300, assertThrows(LoginThrottledException.class, store::create).getRetryAfterSeconds());
        assertThrows(AuthenticationException.class, () -> store.consume(first.id(), null));
        assertThrows(AuthenticationException.class, () -> store.consume(first.id(), second.binding()));
        clock.set(TimeUnit.MINUTES.toNanos(5) - 1);
        assertEquals(first.nonce(), store.consume(first.id(), first.binding()));
        clock.incrementAndGet();
        assertThrows(AuthenticationException.class, () -> store.consume(second.id(), second.binding()));
        store.create();
        store.create();
        clock.addAndGet(TimeUnit.MINUTES.toNanos(5));
        store.create();
    }

    @Test
    void onlyOneConsumerWins() {
        Challenge challenge = store.create();
        assertEquals(1, IntStream.range(0, 32).parallel().filter(index -> {
            try {
                store.consume(challenge.id(), challenge.binding());
                return true;
            } catch (AuthenticationException rejected) {
                return false;
            }
        }).count());
    }
}
