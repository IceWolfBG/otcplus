package com.icewolf.otcplus.seat;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Estimates the sitting height of a block from the shape players actually collide with.
 *
 * <p>{@link VoxelShape#toAabbs()} re-decomposes a shape into boxes; a continuous centre column
 * (base, post and seat joined together) can carve the seat slab into boxes that no longer cover
 * the block centre. Sampling the top height at a horizontal grid instead finds the largest flat
 * surface directly, which is the seat board for stools, chairs and sofas while ignoring narrow
 * backs and armrests.
 */
public final class SeatSurfaceEstimator {
    private static final int GRID = 16;
    private static final int MAX_HEIGHT = 20;
    private static final int MIN_CELLS = 4;
    private static final double EPSILON = 1.0E-4D;

    private SeatSurfaceEstimator() {}

    public static float estimate(VoxelShape shape) {
        if (shape.isEmpty()) return SeatRecord.DEFAULT_SURFACE;

        int[] cells = new int[MAX_HEIGHT + 1];
        int[] centreCells = new int[MAX_HEIGHT + 1];
        for (int x = 0; x < GRID; x++) {
            for (int z = 0; z < GRID; z++) {
                double px = (x + 0.5D) / GRID;
                double pz = (z + 0.5D) / GRID;
                double y = shape.max(Direction.Axis.Y, px, pz);
                if (!Double.isFinite(y)) continue;
                int level = (int) Math.round(y * 16.0D);
                if (level <= 0 || level > MAX_HEIGHT) continue;
                cells[level]++;
                boolean central = (x == GRID / 2 - 1 || x == GRID / 2)
                        && (z == GRID / 2 - 1 || z == GRID / 2);
                if (central) centreCells[level]++;
            }
        }

        int best = pick(cells, centreCells, true);
        if (best < 0) best = pick(cells, centreCells, false);
        if (best < 0) return SeatRecord.DEFAULT_SURFACE;
        return Math.min(2.0F, Math.max(0.0625F, best / 16.0F));
    }

    private static int pick(int[] cells, int[] centreCells, boolean requireCentre) {
        int best = -1;
        for (int level = 1; level <= MAX_HEIGHT; level++) {
            if (cells[level] < MIN_CELLS) continue;
            if (requireCentre && centreCells[level] == 0) continue;
            if (best < 0 || cells[level] > cells[best]
                    || (cells[level] == cells[best] && centreCells[level] > centreCells[best])) {
                best = level;
            }
        }
        return best;
    }
}