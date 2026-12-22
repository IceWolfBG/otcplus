package com.icewolf.otcplus.seat;

import cn.breezeth.ordertocook.block.ChairBlock;
import cn.breezeth.ordertocook.core.OrderNpcManager;
import cn.breezeth.ordertocook.entity.SeatEntity;
import cn.breezeth.ordertocook.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.HashMap;
import java.util.Map;

/**
 * Bridges registered foreign seats to the contract Order To Cook expects.
 *
 * <p>The trick: OTC decides "is this a chair" in a dozen separate places, always by comparing the
 * block at a position with its own chair block. Rather than rewriting each comparison we intercept
 * the moment it reads the block state and answer with an OTC chair state whose facing matches the
 * registered seat. Every downstream check then passes unchanged, including the ones that read
 * {@code FACING} to seat a customer and to place the plate.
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

        // The plate and the customer both sit around the block centre, so prefer the highest box
        // that actually covers the centre column (that is the seat, not an armrest edge).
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

    /** Before mounting, preserve the exact Y offset chosen by OTC for this customer. */
    public static Vec3 seatPosition(SeatEntity seat, double x, double y, double z) {
        Level level = seat.level();
        SeatData data = SeatData.of(level);
        if (data == null || data.isEmpty()) return new Vec3(x, y, z);
        BlockPos chair = taggedChairPos(seat);
        if (chair == null) chair = SeatHeight.chair(x, y, z);
        SeatRecord record = data.get(level, chair);
        if (record == null || record.skinMissing()) return new Vec3(x, y, z);
        return position(level, chair, SeatHeight.adjusted(y, record.seatSurface()));
    }

    private static Vec3 position(Level level, BlockPos chair, double y) {
        // Sable owns plot coordinates. Its renderer projects them into the moving world.
        if (!SableSeats.available() || SableSeats.insidePlotAt(level, chair))
            return new Vec3(chair.getX()+0.5, y, chair.getZ()+0.5);
        return SableSeats.projectSeat(level, chair, y);
    }

    private static BlockPos taggedChairPos(SeatEntity seat) {
        String prefix = OrderNpcManager.TAG_CHAIR_SEAT_POS_PREFIX;
        for (String tag : seat.getTags()) {
            if (!tag.startsWith(prefix)) continue;
            try {
                return BlockPos.of(Long.parseLong(tag.substring(prefix.length())));
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    /** Recompute from the physical seat, never from an already adjusted height. */
    public static void repositionSeat(SeatEntity seat) {
        if (!(seat.level() instanceof ServerLevel level)
                || !(seat.getFirstPassenger() instanceof net.minecraft.world.entity.LivingEntity rider)) return;
        BlockPos chair = taggedChairPos(seat);
        if (chair == null) return;
        SeatData data = SeatData.of(level);
        SeatRecord record = data == null ? null : data.get(level, chair);
        if (record == null || record.skinMissing()) return;
        boolean maid = cn.breezeth.ordertocook.compat.TouhouLittleMaidCustomerCompat.isTouhouMaid(rider);
        double y = SeatHeight.riding(chair.getY(), record.seatSurface(), maid);
        Vec3 target = position(level, chair, y);

        // One centimetre of slack: below that the move is noise, not motion.
        if (seat.position().distanceToSqr(target) <= 1.0E-4D) return;

        seat.setPos(target.x, target.y, target.z);
        // Move the rider in the same instant. OTC seats its passenger during the seat's own tick,
        // and entity tick order is not guaranteed, so a passenger ticked earlier in the same tick
        // would otherwise spend the frame at the previous position and read as a stutter.
        for (Entity passenger : seat.getPassengers()) {
            passenger.setPos(target.x, target.y, target.z);
        }
    }
}
