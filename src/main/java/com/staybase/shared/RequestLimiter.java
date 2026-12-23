package com.staybase.shared;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/** Counts requests per address in one-minute windows. Old windows are dropped, so memory stays small. */
class RequestLimiter {

    private record Window(long minute, ConcurrentHashMap<String, AtomicInteger> counts) {}

    private final int limit;
    private final AtomicReference<Window> current = new AtomicReference<>(new Window(-1, new ConcurrentHashMap<>()));

    RequestLimiter(int limit) {
        this.limit = limit;
    }

    boolean allow(String address, long epochMillis) {
        long minute = epochMillis / 60_000;
        Window window = current.updateAndGet(
                old -> old.minute() == minute ? old : new Window(minute, new ConcurrentHashMap<>()));
        return window.counts()
                        .computeIfAbsent(address, key -> new AtomicInteger())
                        .incrementAndGet()
                <= limit;
    }
}
