package com.icewolf.otcplus.mixin;

import cn.breezeth.ordertocook.core.OrderNpcManager;
import cn.breezeth.ordertocook.entity.SeatEntity;
import com.icewolf.otcplus.seat.SeatLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Teaches Order To Cook that registered foreign blocks are chairs.
 *
 * <p>OTC asks "is this my chair?" in a dozen scattered places, always by reading the block state
 * first. Instead of rewriting each comparison we answer that read with an equivalent OTC chair
 * state — same facing, so seating direction and plate placement stay consistent. Nothing else in
 * OTC has to change, and a missing redirect simply degrades to vanilla behaviour.
 *
 * <p>{@code remap = false} with SRG names because this targets a mod class, not Minecraft.
 */
@Mixin(value = OrderNpcManager.class, remap = false)
public abstract class OrderNpcManagerSeatMixin {

    // ---- chair detection -------------------------------------------------

    @Redirect(method = "findEmptyChair",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/server/level/ServerLevel;m_8055_(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"))
    private static BlockState otcplus$findEmptyChair(ServerLevel level, BlockPos pos) {
        return SeatLookup.spoof(level, pos);
    }

    @Redirect(method = "findSpawnPosNormal",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/server/level/ServerLevel;m_8055_(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"))
    private static BlockState otcplus$findSpawnPosNormal(ServerLevel level, BlockPos pos) {
        return SeatLookup.spoof(level, pos);
    }

    @Redirect(method = "isHeadClear",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/level/Level;m_8055_(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"))
    private static BlockState otcplus$isHeadClear(Level level, BlockPos pos) {
        return SeatLookup.spoof(level, pos);
    }

    @Redirect(method = "spawnPreparedNpc",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/server/level/ServerLevel;m_8055_(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"))
    private static BlockState otcplus$spawnPreparedNpc(ServerLevel level, BlockPos pos) {
        return SeatLookup.spoof(level, pos);
    }

    @Redirect(method = "getCustomerPlateDisplayPos",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/level/Level;m_8055_(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"))
    private static BlockState otcplus$plateDisplayPos(Level level, BlockPos pos) {
        return SeatLookup.spoof(level, pos);
    }

    @Redirect(method = "normalizePersistedCustomerSeatHeights",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/server/level/ServerLevel;m_8055_(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"))
    private static BlockState otcplus$normalizeHeights(ServerLevel level, BlockPos pos) {
        return SeatLookup.spoof(level, pos);
    }

    @Redirect(method = "recoverOrphanedChairCustomers",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/server/level/ServerLevel;m_8055_(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"))
    private static BlockState otcplus$recoverOrphans(ServerLevel level, BlockPos pos) {
        return SeatLookup.spoof(level, pos);
    }

    // ---- seat height -----------------------------------------------------

    @Redirect(method = "spawnPreparedNpc",
            at = @At(value = "INVOKE",
                    target = "Lcn/breezeth/ordertocook/entity/SeatEntity;m_6034_(DDD)V"))
    private static void otcplus$spawnSeatHeight(SeatEntity seat, double x, double y, double z) {
        seat.setPos(x, SeatLookup.adjustSeatY(seat.level(), x, y, z), z);
    }

    @Redirect(method = "normalizePersistedCustomerSeatHeights",
            at = @At(value = "INVOKE",
                    target = "Lcn/breezeth/ordertocook/entity/SeatEntity;m_6034_(DDD)V"))
    private static void otcplus$normalizeSeatHeight(SeatEntity seat, double x, double y, double z) {
        seat.setPos(x, SeatLookup.adjustSeatY(seat.level(), x, y, z), z);
    }

    @Redirect(method = "recoverOrphanedChairCustomers",
            at = @At(value = "INVOKE",
                    target = "Lcn/breezeth/ordertocook/entity/SeatEntity;m_6034_(DDD)V"))
    private static void otcplus$recoverSeatHeight(SeatEntity seat, double x, double y, double z) {
        seat.setPos(x, SeatLookup.adjustSeatY(seat.level(), x, y, z), z);
    }
}
