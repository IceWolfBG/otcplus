package com.icewolf.otcplus.seat;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;

/**
 * One registered seat. Order To Cook only understands its own chair block, so instead of
 * copying a foreign block's appearance onto an OTC chair we do the opposite: the foreign
 * block stays where it is and OTC is told "this position is a chair".
 *
 * @param skin       registry id of the block physically occupying the position
 * @param block      resolved block for fast identity checks; null when the id is unknown
 *                   (which means the providing mod was removed and the seat must be reverted)
 * @param facing     horizontal facing handed to Order To Cook, 0..3, controls where the
 *                   customer looks and therefore where the plate is served
 * @param seatSurface height of the sitting surface in blocks; OTC's own chair is 9/16
 */
public record SeatRecord(ResourceLocation skin, Block block, int facing, float seatSurface) {

    public static final float DEFAULT_SURFACE = 9.0F / 16.0F;

    public int normalizedFacing() {
        int value = facing % 4;
        return value < 0 ? value + 4 : value;
    }

    /** True when the position still holds the block we registered, not something a player swapped in. */
    public boolean holdsSkin(Block actual) {
        return block != null && block == actual;
    }

    public boolean skinMissing() {
        return block == null;
    }

    public SeatRecord withSurface(float surface) {
        return new SeatRecord(skin, block, facing, surface);
    }

    public SeatRecord withFacing(int newFacing) {
        return new SeatRecord(skin, block, newFacing, seatSurface);
    }
}
