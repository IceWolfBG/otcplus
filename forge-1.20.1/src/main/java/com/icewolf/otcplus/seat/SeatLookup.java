package com.icewolf.otcplus.seat;

import cn.breezeth.ordertocook.block.ChairBlock;
import cn.breezeth.ordertocook.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.HashMap;
import java.util.Map;

/**
 * Bridges registered foreign seats to the contract Order To Cook expects.
 *
 * <p>The key trick: OTC decides "is this a chair" by comparing the block at a position with its
 * own chair block, in many separate places. Rather than rewriting each of those comparisons we
 * intercept the moment it reads the block state and answer with an OTC chair state whose facing
 * matches the registered seat. Every downstream check then passes unchanged, including the ones
 * that read {@code FACING} to seat a customer and to place the plate.
 */
public final class SeatLookup {
    private static final Map<BlockState, Float> SURFACE_CACHE = new HashMap<>(64);

    private SeatLookup() {}

    public static BlockState chairState(int facing) {
        return ModBlocks.CHAIR.get().defaultBlockState()
                .setValue(ChairBlock.FACING, Direction.from2DDataValue(facing & 3));
    }

    /**
     * Returns the state OTC should see at {@code pos}: an equivalent chair state when the position
     * is a registered seat, otherwise the real state untouched.
     */
    public static BlockState spoof(Level level, BlockPos pos) {
        BlockState actual = level.getBlockState(pos);
        if (!(level instanceof ServerLevel)) return actual;
        if (actual.isAir() || actual.getBlock() instanceof ChairBlock) return actual;

        SeatData data = SeatData.of(level);
        if (data == null || !data.knowsBlock(actual.getBlock())) return actual;

        SeatRecord record = data.get(level, pos);
        if (record == null || !record.holdsSkin(actual.getBlock())) return actual;

        return chairState(record.normalizedFacing());
    }

    /** Sitting surface height of a block, measured once and cached per state. */
    public static float seatSurface(BlockState state) {
        Float cached = SURFACE_CACHE.get(state);
        if (cached != null) return cached;

        float measured = measureSurface(state);
        SURFACE_CACHE.put(state, measured);
        return measured;
    }

    private static float measureSurface(BlockState state) {
        VoxelShape shape = state.getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO, CollisionContext.empty());
        if (shape.isEmpty()) return SeatRecord.DEFAULT_SURFACE;

        // The plate and the customer both sit around the block centre, so prefer the highest
        // box that actually covers the centre column (that is the seat, not an armrest edge).
        double best = -1.0D;
        for (AABB box : shape.toAabbs()) {
            boolean coversCentre = box.minX <= 0.5D && box.maxX >= 0.5D
                    && box.minZ <= 0.5D && box.maxZ >= 0.5D;
            if (coversCentre) {
                best = Math.max(best, box.maxY);
            }
        }
        if (best <= 0.0D) {
            best = shape.max(Direction.Axis.Y);
        }
        return (float) Math.min(Math.max(best, 0.0625D), 2.0D);
    }

    /** Preserve OTC's per-rider offset and only replace the chair surface. */
    public static double adjustSeatY(Level level, double x, double y, double z) {
        if (!(level instanceof ServerLevel)) return y;
        SeatData data = SeatData.of(level);
        if (data == null || data.isEmpty()) return y;
        BlockPos chair = SeatHeight.chair(x, y, z);
        SeatRecord record = data.get(level, chair);
        return record == null || record.skinMissing() ? y : SeatHeight.adjusted(y, record.seatSurface());
    }
}
