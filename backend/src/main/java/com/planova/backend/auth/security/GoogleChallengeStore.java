package com.planova.backend.auth.security;

import com.planova.backend.auth.exception.AuthFailure;
import com.planova.backend.auth.exception.AuthenticationException;
import com.planova.backend.auth.exception.LoginThrottledException;
import java.util.LinkedHashMap;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
public final class GoogleChallengeStore {
    public static final int TTL_SECONDS = 300;
    private static final long TTL = TimeUnit.SECONDS.toNanos(TTL_SECONDS);
    private final LinkedHashMap<String, Pending> pending = new LinkedHashMap<>();
    private final RefreshTokens random;
    private final LongSupplier clock;
    private final int capacity;

    private record Pending(String bindingHash, String nonce, long issued) {
        @Override
        public String toString() {
            return "Pending[redacted]";
        }
    }

    public record Challenge(String id, String binding, String nonce) {
        @Override
        public String toString() {
            return "Challenge[redacted]";
        }
    }

    @Autowired
    public GoogleChallengeStore(RefreshTokens random) {
        this(random, System::nanoTime, 10_000);
    }

    GoogleChallengeStore(RefreshTokens random, LongSupplier clock, int capacity) {
        this.random = random;
        this.clock = clock;
        this.capacity = capacity;
    }

    public synchronized Challenge create() {
        long now = clock.getAsLong();
        while (!pending.isEmpty() && now - pending.firstEntry().getValue().issued() >= TTL) {
            pending.pollFirstEntry();
        }
        if (pending.size() >= capacity) {
            long remaining = TTL - (now - pending.firstEntry().getValue().issued());
            throw new LoginThrottledException(Math.ceilDiv(remaining, TimeUnit.SECONDS.toNanos(1)), true);
        }
        Challenge challenge = new Challenge(random.generate(), random.generate(), random.generate());
        pending.put(challenge.id(), new Pending(RefreshTokens.hash(challenge.binding()), challenge.nonce(), now));
        return challenge;
    }

    public synchronized String consume(String id, String binding) {
        Pending entry = pending.get(id);
        if (entry == null || !random.valid(binding) || !entry.bindingHash().equals(RefreshTokens.hash(binding))) {
            throw new AuthenticationException(AuthFailure.INVALID_AUTH_CHALLENGE);
        }
        pending.remove(id);
        if (clock.getAsLong() - entry.issued() >= TTL) {
            throw new AuthenticationException(AuthFailure.INVALID_AUTH_CHALLENGE);
        }
        return entry.nonce();
    }
}
