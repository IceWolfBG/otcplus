package com.icewolf.otcplus.review;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/** Public, immutable values exposed to the client-side atmosphere glasses. */
public final class AtmospherePreview {
    private AtmospherePreview() {}

    public record Values(int comfort, int beauty, int warmth, int entertainment, int luxury,
                         int patience, int mood, int tipAmount, int decayReduction, int meal) {
        public int[] scores() {
            return new int[]{comfort, beauty, warmth, entertainment, luxury};
        }
    }

    public static Values scan(Level level, BlockPos seat) {
        // OTC's customer snapshot is centered on the customer's block position, which is the
        // registered seat block for ordinary and foreign chairs alike.
        DecorSnapshot snapshot = DecorScanner.capture(level, seat);
        return new Values(snapshot.comfort(), snapshot.beauty(), snapshot.warmth(),
                snapshot.entertainment(), snapshot.luxury(), snapshot.patienceBonus(),
                snapshot.moodBonus(), snapshot.tipBonus(), snapshot.decayReduction(),
                snapshot.mealBonus());
    }

    /**
     * Signature of the block caches covering the seat's scan window.  The value only changes
     * when a block inside the window changes (or the decor rules reload), so the client can
     * skip re-scanning a seat whose signature is unchanged.
     */
    public static long revision(Level level, BlockPos seat) {
        return DecorScanner.windowSignature(level, seat);
    }

    /** Bitmask of the chunk columns currently loaded inside the seat's scan window. */
    public static int chunkMask(Level level, BlockPos seat) {
        return DecorScanner.loadedChunkMask(level, seat);
    }
}
