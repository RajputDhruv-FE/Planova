package com.planova.backend.auth.security;

import com.planova.backend.auth.exception.LoginThrottledException;
import com.planova.backend.auth.validation.AuthenticationValidator;
import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
public final class LoginRateLimiter {
    private static final int MAX_KEYS = 10_000;
    private static final long WINDOW = TimeUnit.MINUTES.toNanos(5);
    private static final long SECOND = TimeUnit.SECONDS.toNanos(1);

    private final LinkedHashMap<String, ArrayDeque<Long>> challenges = new LinkedHashMap<>();
    private final AuthenticationValidator validator;
    private final LongSupplier clock;
    private final LinkedHashMap<String, ArrayDeque<Long>> peers = new LinkedHashMap<>();
    private final LinkedHashMap<String, ArrayDeque<Long>> accounts = new LinkedHashMap<>();

    @Autowired
    public LoginRateLimiter(AuthenticationValidator validator) {
        this(validator, System::nanoTime);
    }

    LoginRateLimiter(AuthenticationValidator validator, LongSupplier clock) {
        this.validator = validator;
        this.clock = clock;
    }

    public void check(String peer, String email) {
        String account = validator.normalizeEmail(email);
        // Never retain oversized inputs. Invalid addresses still consume the peer budget.
        reserve(peer, account.isEmpty() || account.length() > 254 ? null : account);
    }

    public synchronized void checkChallenge(String peer) {
        long now = clock.getAsLong();
        long delay = remaining(challenges, peer, 60, now);
        if (delay > 0) {
            throw new LoginThrottledException(Math.ceilDiv(delay, SECOND), true);
        }
        recordAttempt(challenges, peer, now);
    }

    public void checkGooglePeer(String peer) {
        reserve(peer, null);
    }

    public void checkVerifiedAccount(String normalizedEmail) {
        reserve(null, normalizedEmail);
    }

    private synchronized void reserve(String peer, String account) {
        long now = clock.getAsLong();
        long delay = peer == null ? 0 : remaining(peers, peer, 60, now);
        if (account != null) {
            delay = Math.max(delay, remaining(accounts, account, 10, now));
        }
        if (delay > 0) {
            throw new LoginThrottledException(Math.ceilDiv(delay, SECOND));
        }
        if (peer != null) {
            recordAttempt(peers, peer, now);
        }
        if (account != null) {
            recordAttempt(accounts, account, now);
        }
    }

    private long remaining(LinkedHashMap<String, ArrayDeque<Long>> buckets, String key, int limit, long now) {
        // Entries are ordered by last admitted attempt. Rejections never extend a cooldown.
        while (!buckets.isEmpty() && now - buckets.firstEntry().getValue().getLast() >= WINDOW) {
            buckets.pollFirstEntry();
        }
        ArrayDeque<Long> attempts = buckets.get(key);
        if (attempts == null) {
            if (buckets.size() >= MAX_KEYS) {
                return WINDOW - (now - buckets.firstEntry().getValue().getLast());
            }
            return 0;
        }
        while (!attempts.isEmpty() && now - attempts.getFirst() >= WINDOW) {
            attempts.removeFirst();
        }
        return attempts.size() >= limit ? WINDOW - (now - attempts.getFirst()) : 0;
    }

    private void recordAttempt(LinkedHashMap<String, ArrayDeque<Long>> buckets, String key, long now) {
        ArrayDeque<Long> attempts = buckets.computeIfAbsent(key, ignored -> new ArrayDeque<>());
        attempts.addLast(now);
        buckets.putLast(key, attempts);
    }
}
