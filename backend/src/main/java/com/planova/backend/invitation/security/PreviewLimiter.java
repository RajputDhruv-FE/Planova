package com.planova.backend.invitation.security;

import com.planova.backend.invitation.exception.InvitationException;
import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;
import org.springframework.stereotype.Component;

@Component
public final class PreviewLimiter {
    private static final long WINDOW = TimeUnit.MINUTES.toNanos(5);
    private static final int MAX_PEERS = 10000;
    private final LinkedHashMap<String, ArrayDeque<Long>> peers = new LinkedHashMap<>();
    private final LongSupplier clock;

    public PreviewLimiter() {
        this(System::nanoTime);
    }

    PreviewLimiter(LongSupplier clock) {
        this.clock = clock;
    }

    public synchronized void check(String peer) {
        long now = clock.getAsLong();
        while (!peers.isEmpty() && now - peers.firstEntry().getValue().getLast() >= WINDOW) {
            peers.pollFirstEntry();
        }
        if (peers.size() >= MAX_PEERS && !peers.containsKey(peer)) {
            throw InvitationException.limited(300);
        }
        ArrayDeque<Long> attempts = peers.computeIfAbsent(peer, key -> new ArrayDeque<>());
        while (!attempts.isEmpty() && now - attempts.getFirst() >= WINDOW) {
            attempts.removeFirst();
        }
        if (attempts.size() >= 60) {
            throw InvitationException.limited(Math.ceilDiv(WINDOW - (now - attempts.getFirst()), 1_000_000_000L));
        }
        attempts.addLast(now);
        peers.putLast(peer, attempts);
    }
}
