package com.icewolf.otcplus.seat;

import net.minecraft.core.BlockPos;

/** OTC supplies the rider-specific height before the passenger is mounted. */
public final class SeatHeight {
    private SeatHeight() {}

    public static BlockPos chair(double x, double otcY, double z) {
        // Default feet offsets are -0.0375 (customer) and +0.525 (maid).
        // Both resolve to the correct block even for stacked chairs below Y=0.
        return BlockPos.containing(x, otcY + 0.25, z);
    }

    public static double adjusted(double otcY, float surface) {
        return otcY + (surface - SeatRecord.DEFAULT_SURFACE);
    }

    public static double riding(int chairY, float surface, boolean maid) {
        return chairY + (double)surface - 0.6 + (maid ? SeatRecord.DEFAULT_SURFACE : 0);
    }
}
