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
    /** Vertical distance OTC sinks a standing customer model into the sitting surface. */
    private static final double CUSTOMER_SINK = 0.6D;

    private static final Map<BlockState, Float> SURFACE_CACHE = new HashMap<>(64);
    private static boolean reportedPlot;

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
        if (actual.getBlock() instanceof ChairBlock) return actual;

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

    /**
     * Where a customer seat entity should be placed.
     *
     * <p>OTC seats customers at {@code chairY + 1 - (1 - surface + sink)} where its own surface is
     * 9/16; generalising that keeps a customer on a tall bar stool instead of sunk into it.
     *
     * <p>The chair is looked up through the seat's own tag rather than through the coordinates
     * handed to us. On a Sable sub-level we rewrite those coordinates into world space, so the
     * values we get back on the next tick are no longer plot coordinates and would never resolve
     * to a chair again — the seat would freeze in place while the structure sailed away.
     */
    public static Vec3 seatPosition(SeatEntity seat, double x, double y, double z) {
        Level level = seat.level();
        if (!(level instanceof ServerLevel)) return new Vec3(x, y, z);

        SeatData data = SeatData.of(level);
        if (data == null || data.isEmpty()) return new Vec3(x, y, z);

        BlockPos chair = taggedChairPos(seat);
        // The very first placement happens before OTC tags the seat; fall back to the coordinates.
        if (chair == null) chair = guessChairPos(data, level, x, y, z);
        if (chair == null) return new Vec3(x, y, z);

        SeatRecord record = data.get(level, chair);
        if (record == null || record.skinMissing()) return new Vec3(x, y, z);

        double seatY = chair.getY() + record.seatSurface() - CUSTOMER_SINK;
        double centerX = chair.getX() + 0.5D;
        double centerZ = chair.getZ() + 0.5D;

        // Inside a structure's plot we must stay in plot coordinates. Sable owns entities there
        // and projects them when rendering; rewriting them into world space takes them out of its
        // hands, which is what makes a customer stutter and suddenly show a name tag again.
        boolean insidePlot = SableSeats.insidePlotAt(level, chair);
        if (!reportedPlot) {
            reportedPlot = true;
            com.icewolf.otcplus.OtcPlus.LOGGER.info(
                    "[OtcPlus] seat plot check: chair={} skin={} insidePlot={} requested=({},{},{})",
                    chair, record.skin(), insidePlot, x, y, z);
        }
        if (insidePlot) {
            return new Vec3(centerX, seatY, centerZ);
        }

        return SableSeats.projectSeat(level, chair, seatY);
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

    private static BlockPos guessChairPos(SeatData data, Level level, double x, double y, double z) {
        BlockPos base = BlockPos.containing(x, y, z);
        for (int dy = -2; dy <= 3; dy++) {
            BlockPos candidate = base.offset(0, dy, 0);
            if (data.get(level, candidate) == null) continue;
            if (Math.abs(candidate.getX() + 0.5D - x) > 0.01D) continue;
            if (Math.abs(candidate.getZ() + 0.5D - z) > 0.01D) continue;
            return candidate;
        }
        return null;
    }

    /**
     * Keeps a customer seat glued to its chair when that chair rides a Sable structure.
     *
     * <p>OTC only repositions a seat when the stored height no longer matches, and our height
     * formula matches OTC's exactly — so a structure that slides without changing height never
     * triggers a reposition and the customer gets left behind. Driving it from the seat's own tick
     * removes that dependency entirely.
     */
    public static void repositionSeat(SeatEntity seat) {
        if (seat.level().isClientSide()) return;

        Vec3 target = seatPosition(seat, seat.getX(), seat.getY(), seat.getZ());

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
