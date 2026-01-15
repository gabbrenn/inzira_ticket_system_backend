package com.inzira.shared.rate;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Simple sliding window rate limiter (per key) for SSE registrations.
 * Window: 1 minute. Limit: 10 new connections per key.
 * Keys can be userId (preferred) or fallback to IP.
 */
public class SseRateLimiter {

    private static final class Window {
        volatile long windowStartEpochMillis;
        final AtomicInteger count = new AtomicInteger(0);
    }

    private final Map<String, Window> windows = new ConcurrentHashMap<>();
    private final int limit;
    private final long windowSizeMs;

    public SseRateLimiter(int limit, long windowSizeMs) {
        this.limit = limit;
        this.windowSizeMs = windowSizeMs;
    }

    public boolean tryAcquire(String key) {
        long now = Instant.now().toEpochMilli();
        Window w = windows.computeIfAbsent(key, k -> {
            Window nw = new Window();
            nw.windowStartEpochMillis = now;
            return nw;
        });
        synchronized (w) { // very short critical section per key
            if (now - w.windowStartEpochMillis >= windowSizeMs) {
                w.windowStartEpochMillis = now;
                w.count.set(0);
            }
            if (w.count.get() >= limit) {
                return false;
            }
            w.count.incrementAndGet();
            return true;
        }
    }

    public int getCurrentCount(String key) {
        Window w = windows.get(key);
        if (w == null) return 0;
        long now = Instant.now().toEpochMilli();
        if (now - w.windowStartEpochMillis >= windowSizeMs) return 0;
        return w.count.get();
    }
}
