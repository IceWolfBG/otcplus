package com.icewolf.otcplus.mixin;

import cn.breezeth.ordertocook.item.TakeoutBagItem;
import com.icewolf.otcplus.seat.SeatLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Takeout/delivery service rotates the served plate to face away from the chair's backrest.
 * It reads the chair facing the same way the rest of OTC does, so it gets the same treatment.
 */
@Mixin(value = TakeoutBagItem.class, remap = false)
public abstract class TakeoutBagSeatMixin {

    @Redirect(method = "resolvePlateFacing",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/server/level/ServerLevel;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"))
    private static BlockState otcplus$resolvePlateFacing(ServerLevel level, BlockPos pos) {
        return SeatLookup.spoof(level, pos);
    }
}
