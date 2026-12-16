package com.icewolf.otcplus.seat;

import com.icewolf.otcplus.OtcPlus;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

/**
 * Guard between the seat logic and Sable. Everything that touches a Sable class lives in
 * {@link SableSeatBridge}, which is only loaded when the mod is actually present, so OtcPlus keeps
 * working on a vanilla installation.
 */
public final class SableSeats {
    private static boolean available;
    private static boolean reported;

    private SableSeats() {}

    public static void init() {
        available = ModList.get().isLoaded("sable");
    }

    public static boolean available() {
        return available;
    }

    public static Vec3 projectSeat(Level level, BlockPos chair, double seatY) {
        Vec3 plot = new Vec3(chair.getX() + 0.5D, seatY, chair.getZ() + 0.5D);
        if (!available) return plot;

        Vec3 world = SableSeatBridge.project(level, chair, plot);
        if (!reported && world.distanceToSqr(plot) > 1.0E-6D) {
            reported = true;
            OtcPlus.LOGGER.info("[OtcPlus] Sable projection active: plot {} -> world {}", plot, world);
        }
        return world;
    }

    public static boolean inSubLevel(Level level, BlockPos pos) {
        if (!available) return false;
        return SableSeatBridge.inSubLevel(level, pos);
    }

    /** Where a command should scan for restaurant blocks: the player's plot position if riding a structure. */
    public static BlockPos scanOrigin(ServerPlayer player, BlockPos fallback) {
        if (!available) return fallback;
        return SableSeatBridge.plotPositionOf(player, fallback);
    }

    /** True when Sable already owns this entity's position because it sits inside a plot. */
    public static boolean insidePlot(net.minecraft.world.entity.Entity entity) {
        if (!available) return false;
        return SableSeatBridge.insidePlot(entity);
    }

    /** True when that position belongs to a structure's plot space. */
    public static boolean insidePlotAt(Level level, BlockPos pos) {
        if (!available) return false;
        return SableSeatBridge.inSubLevel(level, pos);
    }

    /** Render-time pose for a seat on a structure, or null when the seat is in the world or Sable is absent. */
    public static SeatRenderPose renderPose(Level level, BlockPos pos, float partialTick) {
        if (!available) return null;
        return SableSeatBridge.renderPose(level, pos, partialTick);
    }
}
