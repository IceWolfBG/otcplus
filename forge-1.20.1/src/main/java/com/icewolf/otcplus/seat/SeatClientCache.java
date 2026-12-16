package com.icewolf.otcplus.seat;

import java.util.HashMap;
import java.util.Map;

/** Client-side mirror of registered seats, fed by {@link SeatNetwork}. Renderer-only. */
public final class SeatClientCache {
    private static final Map<String, Map<Long, Integer>> DIMS = new HashMap<>();

    private SeatClientCache() {}

    public static void replaceDimension(String dimKey, Map<Long, Integer> faces) {
        DIMS.put(dimKey, new HashMap<>(faces));
    }

    public static void set(String dimKey, long posLong, int facing) {
        DIMS.computeIfAbsent(dimKey, k -> new HashMap<>()).put(posLong, facing);
    }

    public static void clear(String dimKey, long posLong) {
        Map<Long, Integer> bucket = DIMS.get(dimKey);
        if (bucket != null) bucket.remove(posLong);
    }

    public static Map<Long, Integer> entries(String dimKey) {
        return DIMS.getOrDefault(dimKey, Map.of());
    }

    public static void clearAll() {
        DIMS.clear();
    }
}
