package com.icewolf.otcplus.review;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * Monotonic revision bumped whenever a chunk section's decor cache is invalidated or the
 * decor rules are reloaded. Clients compare the summed revision of the sections around a seat
 * to decide whether the seat needs to be re-scanned at all.
 */
public final class DecorCacheRevisions {
    private static final AtomicInteger REVISION = new AtomicInteger();

    private DecorCacheRevisions() {}

    public static void bump() {
        REVISION.incrementAndGet();
    }

    static int current() {
        return REVISION.get();
    }
}