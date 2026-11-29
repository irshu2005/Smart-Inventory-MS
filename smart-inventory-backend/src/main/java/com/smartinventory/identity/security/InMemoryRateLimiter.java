package com.smartinventory.identity.security;

import java.time.Duration;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Fixed-window limiter with a hard cap on tracked keys.
 * Expired windows are removed. Active windows are never evicted to make room for a new key.
 * A new key is rejected when the map is full, so random usernames cannot push a real bucket out.
 */
public final class InMemoryRateLimiter {

    private final int maxEntries;
    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();

    public InMemoryRateLimiter(int maxEntries) {
        if (maxEntries < 1) {
            throw new IllegalArgumentException("Rate limiter capacity must be at least 1.");
        }
        this.maxEntries = maxEntries;
    }

    public boolean allow(String key, int limit, Duration window) {
        long now = System.currentTimeMillis();
        long windowMillis = Math.max(1, window.toMillis());
        synchronized (windows) {
            evictExpired(now);
            Window current = windows.get(key);
            if (current != null && current.expiresAt <= now) {
                windows.remove(key);
                current = null;
            }
            if (current == null) {
                if (windows.size() >= maxEntries) {
                    return false;
                }
                current = new Window(now + windowMillis);
                windows.put(key, current);
            }
            if (current.count >= limit) {
                return false;
            }
            current.count++;
            return true;
        }
    }

    public int size() {
        synchronized (windows) {
            return windows.size();
        }
    }

    public void clear() {
        synchronized (windows) {
            windows.clear();
        }
    }

    private void evictExpired(long now) {
        Iterator<Map.Entry<String, Window>> entries = windows.entrySet().iterator();
        while (entries.hasNext()) {
            if (entries.next().getValue().expiresAt <= now) {
                entries.remove();
            }
        }
    }

    private static final class Window {
        private final long expiresAt;
        private int count;

        private Window(long expiresAt) {
            this.expiresAt = expiresAt;
        }
    }
}
