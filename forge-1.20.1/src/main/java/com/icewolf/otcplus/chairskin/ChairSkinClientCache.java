package com.icewolf.otcplus.chairskin;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

import java.util.HashMap;
import java.util.Map;

/**
 * Client-side mirror of the server's chair bindings. The render mixin reads this
 * (getBlockModel runs client-side only). Kept in sync by ChairSkinNetwork packets.
 */
public final class ChairSkinClientCache {
    private ChairSkinClientCache() {}

    /** dimension key -> (posLong -> entry) */
    private static final Map<String, Map<Long, ChairSkinEntry>> CACHE = new HashMap<>();

    public static void clearAll() {
        CACHE.clear();
    }

    /** Full replace for one dimension (sent on login / dimension change). */
    public static void replaceDimension(String dimKey, Map<Long, ChairSkinEntry> entries) {
        CACHE.put(dimKey, new HashMap<>(entries));
    }

    public static void set(String dimKey, BlockPos pos, ChairSkinEntry entry) {
        CACHE.computeIfAbsent(dimKey, k -> new HashMap<>()).put(pos.asLong(), entry);
    }

    public static void clear(String dimKey, BlockPos pos) {
        Map<Long, ChairSkinEntry> dim = CACHE.get(dimKey);
        if (dim != null) {
            dim.remove(pos.asLong());
        }
    }

    public static ChairSkinEntry get(Level level, BlockPos pos) {
        if (level == null) return null;
        Map<Long, ChairSkinEntry> dim = CACHE.get(ChairSkinData.dimKey(level));
        return dim == null ? null : dim.get(pos.asLong());
    }

    /** Snapshot of all bindings in the current dimension, for BER forwarding. */
    public static Map<Long, ChairSkinEntry> entriesForCurrentDimension() {
        Level level = Minecraft.getInstance().level;
        if (level == null) return null;
        Map<Long, ChairSkinEntry> dim = CACHE.get(ChairSkinData.dimKey(level));
        return dim == null ? null : new HashMap<>(dim);
    }

    /** Convenience for the render mixin, which has no Level argument. */
    public static ChairSkinEntry getClientSide(long posLong) {
        Level level = Minecraft.getInstance().level;
        if (level == null) return null;
        Map<Long, ChairSkinEntry> dim = CACHE.get(ChairSkinData.dimKey(level));
        return dim == null ? null : dim.get(posLong);
    }
}
