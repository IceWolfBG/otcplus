package com.icewolf.otcplus.seat;

import java.util.HashMap;
import java.util.Map;

/** Client-side mirror of registered seats, fed by {@link SeatNetwork}. Renderer-only. */
public final class SeatClientCache {
    private static final Map<String, Map<Long, Integer>> DIMS = new HashMap<>();
    private static final Map<String, Map<Long, Float>> SURFACES = new HashMap<>();

    private SeatClientCache() {}

    public static void replaceDimension(String dimKey, Map<Long, Integer> faces, Map<Long, Float> surfaces) {
        DIMS.put(dimKey, new HashMap<>(faces));
        Map<Long, Float> heights = new HashMap<>();
        for (Map.Entry<Long, Integer> e : faces.entrySet()) {
            Float surface = surfaces.get(e.getKey());
            heights.put(e.getKey(), surface == null ? SeatRecord.DEFAULT_SURFACE : surface);
        }
        SURFACES.put(dimKey, heights);
    }

    public static void replaceDimension(String dimKey, Map<Long, Integer> faces) {
        replaceDimension(dimKey, faces, Map.of());
    }

    public static void set(String dimKey, long posLong, int facing, float surface) {
        DIMS.computeIfAbsent(dimKey, k -> new HashMap<>()).put(posLong, facing);
        SURFACES.computeIfAbsent(dimKey, k -> new HashMap<>()).put(posLong, surface);
    }

    public static void set(String dimKey, long posLong, int facing) {
        set(dimKey, posLong, facing, SeatRecord.DEFAULT_SURFACE);
    }

    public static void clear(String dimKey, long posLong) {
        Map<Long, Integer> bucket = DIMS.get(dimKey);
        if (bucket != null) bucket.remove(posLong);
        Map<Long, Float> surfaces = SURFACES.get(dimKey);
        if (surfaces != null) surfaces.remove(posLong);
    }

    public static Map<Long, Integer> entries(String dimKey) {
        return DIMS.getOrDefault(dimKey, Map.of());
    }

    /** Sitting surface height in blocks measured from the block's bottom, matching the server record. */
    public static float surface(String dimKey, long posLong) {
        Map<Long, Float> surfaces = SURFACES.get(dimKey);
        if (surfaces == null) return SeatRecord.DEFAULT_SURFACE;
        Float surface = surfaces.get(posLong);
        return surface == null ? SeatRecord.DEFAULT_SURFACE : surface;
    }

    public static void clearAll() {
        DIMS.clear();
        SURFACES.clear();
    }
}