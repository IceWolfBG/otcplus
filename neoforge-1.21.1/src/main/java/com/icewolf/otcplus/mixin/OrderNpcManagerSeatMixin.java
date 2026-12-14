package com.icewolf.otcplus.mixin;

import cn.breezeth.ordertocook.core.OrderNpcManager;
import cn.breezeth.ordertocook.entity.SeatEntity;
import com.icewolf.otcplus.seat.SeatLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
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
 * <p>{@code remap = false} because this targets a mod class, not Minecraft.
 */
@Mixin(value = OrderNpcManager.class, remap = false)
public abstract class OrderNpcManagerSeatMixin {

    // ---- chair detection -------------------------------------------------

    @Redirect(method = "findEmptyChair",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/server/level/ServerLevel;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"))
    private static BlockState otcplus$findEmptyChair(ServerLevel level, BlockPos pos) {
        return SeatLookup.spoof(level, pos);
    }

    @Redirect(method = "findSpawnPosNormal",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/server/level/ServerLevel;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"))
    private static BlockState otcplus$findSpawnPosNormal(ServerLevel level, BlockPos pos) {
        return SeatLookup.spoof(level, pos);
    }

    @Redirect(method = "isHeadClear",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/level/Level;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"))
    private static BlockState otcplus$isHeadClear(Level level, BlockPos pos) {
        return SeatLookup.spoof(level, pos);
    }

    @Redirect(method = "spawnPreparedNpc",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/server/level/ServerLevel;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"))
    private static BlockState otcplus$spawnPreparedNpc(ServerLevel level, BlockPos pos) {
        return SeatLookup.spoof(level, pos);
    }

    @Redirect(method = "getCustomerPlateDisplayPos",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/level/Level;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"))
    private static BlockState otcplus$plateDisplayPos(Level level, BlockPos pos) {
        return SeatLookup.spoof(level, pos);
    }

    @Redirect(method = "normalizePersistedCustomerSeatHeights",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/server/level/ServerLevel;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"))
    private static BlockState otcplus$normalizeHeights(ServerLevel level, BlockPos pos) {
        return SeatLookup.spoof(level, pos);
    }

    @Redirect(method = "recoverOrphanedChairCustomers",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/server/level/ServerLevel;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"))
    private static BlockState otcplus$recoverOrphans(ServerLevel level, BlockPos pos) {
        return SeatLookup.spoof(level, pos);
    }

    // ---- seat position ---------------------------------------------------
    //
    // Also the Sable hook: OTC repositions customer seats every tick, so projecting here keeps a
    // customer glued to a chair that is riding a moving physical structure. Player seats are a
    // different entity and are deliberately left untouched.

    @Redirect(method = "spawnPreparedNpc",
            at = @At(value = "INVOKE",
                    target = "Lcn/breezeth/ordertocook/entity/SeatEntity;setPos(DDD)V"))
    private static void otcplus$spawnSeatPos(SeatEntity seat, double x, double y, double z) {
        Vec3 p = SeatLookup.seatPosition(seat, x, y, z);
        seat.setPos(p.x, p.y, p.z);
    }

    @Redirect(method = "normalizePersistedCustomerSeatHeights",
            at = @At(value = "INVOKE",
                    target = "Lcn/breezeth/ordertocook/entity/SeatEntity;setPos(DDD)V"))
    private static void otcplus$normalizeSeatPos(SeatEntity seat, double x, double y, double z) {
        Vec3 p = SeatLookup.seatPosition(seat, x, y, z);
        seat.setPos(p.x, p.y, p.z);
    }

    @Redirect(method = "recoverOrphanedChairCustomers",
            at = @At(value = "INVOKE",
                    target = "Lcn/breezeth/ordertocook/entity/SeatEntity;setPos(DDD)V"))
    private static void otcplus$recoverSeatPos(SeatEntity seat, double x, double y, double z) {
        Vec3 p = SeatLookup.seatPosition(seat, x, y, z);
        seat.setPos(p.x, p.y, p.z);
    }
}
