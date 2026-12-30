package com.icewolf.otcplus.seat;

import dev.ryanhcode.sable.api.SubLevelHelper;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.plot.LevelPlot;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniondc;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3dc;

import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Every reference to a Sable type lives here so the class is only loaded when Sable is installed.
 * Coordinates inside a sub-level are plot coordinates; the visible structure is that plot moved by
 * the sub-level pose, so anything OTC places in the world must be projected first.
 *
 * <p>All calls are wrapped defensively: a Sable API change degrades to "behaves like vanilla"
 * instead of crashing a restaurant.
 */
public final class SableSeatBridge {
    /** chair pos + dimension -> sub-level. Plot membership almost never changes for a chair. */
    private static final Map<String, SubLevel> SUB_CACHE = new HashMap<>();
    /** chair pos + dimension -> last successfully projected world position. */
    private static final Map<String, Vec3> LAST_WORLD = new HashMap<>();

    private SableSeatBridge() {}

    // Use Sable's live transform for both endpoints, including players standing off the structure.
    public static double distanceToCenterSqr(Level level, Vec3 player, BlockPos pos) {
        return dev.ryanhcode.sable.Sable.HELPER.distanceSquaredWithSubLevels(level, player,
                pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D);
    }

    // Preserve fractional coordinates. The chair cache stores block centres, never label anchors.
    public static Vec3 reviewWorld(Level level, Vec3 point, float partial) {
        var sub = subLevelAt(level, BlockPos.containing(point));
        if (sub == null || sub.isRemoved()) return point;
        Pose3dc pose = sub instanceof ClientSubLevel client ? client.renderPose(partial) : sub.logicalPose();
        return pose.transformPosition(point);
    }

    public static boolean movingGuest(net.minecraft.world.entity.Entity npc) {
        return subLevelAt(npc.level(), npc.blockPosition()) != null
                || dev.ryanhcode.sable.Sable.HELPER.getTrackingOrVehicleSubLevel(npc) != null;
    }

    // Some passengers have already been moved into world space. Convert those back once
    // so that the final rating follows its table even after the passenger is removed.
    public static Vec3 reviewAnchor(net.minecraft.world.entity.Entity npc, Vec3 point) {
        if (subLevelAt(npc.level(), BlockPos.containing(point)) != null) return point;
        var sub = dev.ryanhcode.sable.Sable.HELPER.getTrackingOrVehicleSubLevel(npc);
        return sub == null || sub.isRemoved() ? point : sub.logicalPose().transformPositionInverse(point);
    }

    public static boolean inSubLevel(Level level, BlockPos pos) {
        return resolve(level, pos) != null;
    }

    /**
     * Projects a plot position into world space for a given chair.
     *
     * <p>The sub-level lookup can momentarily return null while Sable is between physics steps.
     * Falling back to plot coordinates in that case makes the entity jump between two coordinate
     * systems once per oscillation — visible as a stuttering customer — so we keep returning the
     * last good world position instead.
     */
    public static Vec3 project(Level level, BlockPos chair, Vec3 plotPoint) {
        String key = cacheKey(level, chair);
        SubLevel subLevel = resolve(level, chair);

        if (subLevel == null) {
            Vec3 last = LAST_WORLD.get(key);
            return last != null ? last : plotPoint;
        }

        try {
            Vector3d point = new Vector3d(plotPoint.x, plotPoint.y, plotPoint.z);
            subLevel.logicalPose().transformPosition(point);
            if (Double.isFinite(point.x) && Double.isFinite(point.y) && Double.isFinite(point.z)) {
                Vec3 world = new Vec3(point.x, point.y, point.z);
                Vec3 previous = LAST_WORLD.get(key);
                // Physics poses carry sub-centimetre noise every tick. Chasing it makes the seat
                // jitter, so keep the previous value unless the structure really moved.
                if (previous != null && previous.distanceToSqr(world) < 9.0E-4D) {
                    return previous;
                }
                LAST_WORLD.put(key, world);
                return world;
            }
        } catch (Throwable ignored) {
        }

        Vec3 last = LAST_WORLD.get(key);
        return last != null ? last : plotPoint;
    }

    /**
     * Plot-space position corresponding to an entity's world position. On the client the local
     * player stays in world coordinates while the ship's blocks live in plot coordinates, so
     * client-side block scans must anchor around this converted position instead.
     */
    public static Vec3 toPlotPosition(Level level, net.minecraft.world.entity.Entity entity, Vec3 world) {
        try {
            SubLevel subLevel = dev.ryanhcode.sable.Sable.HELPER.getTrackingOrVehicleSubLevel(entity);
            if (subLevel == null || subLevel.isRemoved()) return world;
            Vec3 plot = subLevel.logicalPose().transformPositionInverse(world);
            if (plot != null
                    && Double.isFinite(plot.x) && Double.isFinite(plot.y) && Double.isFinite(plot.z)) {
                return plot;
            }
        } catch (Throwable ignored) {
        }
        return world;
    }

    public static BlockPos toWorldPosition(Level level, BlockPos pos) {
        Vec3 plot = new Vec3(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D);
        Vec3 world = project(level, pos, plot);
        if (world.equals(plot)) return pos;
        return BlockPos.containing(world);
    }

    public static UUID structureId(Level level, BlockPos pos) {
        SubLevel subLevel = resolve(level, pos);
        return subLevel == null ? null : subLevel.getUniqueId();
    }

    public static Set<UUID> connectedStructureIds(Level level, BlockPos pos) {
        SubLevel subLevel = resolve(level, pos);
        if (subLevel == null) return Set.of();

        Set<UUID> ids = new LinkedHashSet<>();
        try {
            Collection<SubLevel> chain = SubLevelHelper.getConnectedChain(subLevel);
            if (chain != null) {
                for (SubLevel other : chain) {
                    if (other != null && other.getUniqueId() != null) {
                        ids.add(other.getUniqueId());
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        if (ids.isEmpty() && subLevel.getUniqueId() != null) {
            ids.add(subLevel.getUniqueId());
        }
        return ids;
    }

    /** Drops cached state for a chair that was removed or re-registered. */
    public static void forget(Level level, BlockPos chair) {
        String key = cacheKey(level, chair);
        SUB_CACHE.remove(key);
        LAST_WORLD.remove(key);
    }

    private static String cacheKey(Level level, BlockPos pos) {
        return level.dimension().location() + "@" + pos.asLong();
    }

    private static SubLevel resolve(Level level, BlockPos pos) {
        String key = cacheKey(level, pos);
        SubLevel cached = SUB_CACHE.get(key);
        if (cached != null && !cached.isRemoved()) return cached;

        SubLevel found = subLevelAt(level, pos);
        if (found != null) {
            SUB_CACHE.put(key, found);
            return found;
        }
        SUB_CACHE.remove(key);
        return null;
    }

    private static SubLevel subLevelAt(Level level, BlockPos pos) {
        if (level == null || pos == null) return null;
        try {
            SubLevelContainer container = SubLevelContainer.getContainer(level);
            if (container == null || !container.inBounds(pos)) return null;
            LevelPlot plot = container.getPlot(new ChunkPos(pos));
            return plot == null ? null : plot.getSubLevel();
        } catch (Throwable ignored) {
            return null;
        }
    }

    /**
     * Converts a player's world position into the plot space of the structure they are standing
     * on. Commands that scan "near the player" for a block otherwise look at empty world
     * coordinates while the restaurant blocks live inside the structure's plot.
     */
    public static BlockPos plotPositionOf(ServerPlayer player, BlockPos fallback) {
        try {
            SubLevel subLevel = dev.ryanhcode.sable.Sable.HELPER.getTrackingOrVehicleSubLevel(player);
            if (subLevel == null) return fallback;
            Vec3 plot = subLevel.logicalPose().transformPositionInverse(player.position());
            if (plot != null
                    && Double.isFinite(plot.x) && Double.isFinite(plot.y) && Double.isFinite(plot.z)) {
                return BlockPos.containing(plot);
            }
        } catch (Throwable ignored) {
        }
        return fallback;
    }

    /**
     * True when the entity already lives inside a structure's plot coordinate space.
     *
     * <p>That is the normal state for seats on a Sable structure, and it is exactly why chairs
     * from Order To Cook itself follow a moving ship: the entity never leaves the plot, and Sable
     * projects it into the world when rendering. Rewriting such an entity into world coordinates
     * takes it out of Sable's hands and leaves us dragging it by hand every tick.
     */
    public static boolean insidePlot(net.minecraft.world.entity.Entity entity) {
        try {
            return dev.ryanhcode.sable.Sable.HELPER.getContaining(entity) != null;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * Render-time placement of a seat that lives on a structure.
     *
     * <p>{@link ClientSubLevel#renderPose(float)} carries the interpolated pose, so the outline
     * frame moves smoothly with the ship instead of stepping once per tick. World-side seats
     * return null and the caller falls back to a plain AABB.
     */
    public static SeatRenderPose renderPose(Level level, BlockPos pos, float partialTick) {
        SubLevel subLevel = subLevelAt(level, pos);
        if (subLevel == null) return null;
        try {
            Pose3dc pose = subLevel instanceof ClientSubLevel client
                    ? client.renderPose(partialTick)
                    : subLevel.logicalPose();
            if (pose == null) return null;

            Vec3 center = pose.transformPosition(
                    new Vec3(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D));
            if (center == null
                    || !Double.isFinite(center.x) || !Double.isFinite(center.y) || !Double.isFinite(center.z)) {
                return null;
            }
            Quaterniondc q = pose.orientation();
            Quaternionf rotation = new Quaternionf((float) q.x(), (float) q.y(), (float) q.z(), (float) q.w());
            Vector3dc s = pose.scale();
            return new SeatRenderPose(center, rotation, (float) s.x(), (float) s.y(), (float) s.z());
        } catch (Throwable ignored) {
            return null;
        }
    }
}
