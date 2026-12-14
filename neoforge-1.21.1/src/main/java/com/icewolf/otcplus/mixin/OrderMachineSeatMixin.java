package com.icewolf.otcplus.mixin;

import cn.breezeth.ordertocook.block.entity.OrderMachineBlockEntity;
import com.icewolf.otcplus.seat.SeatLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * The order machine refuses to take orders when it cannot see a chair nearby. Without this the
 * whole restaurant looks "no seats" as soon as the player furnishes it with other mods' chairs.
 */
@Mixin(value = OrderMachineBlockEntity.class, remap = false)
public abstract class OrderMachineSeatMixin {

    @Redirect(method = "hasChairAround",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/server/level/ServerLevel;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"))
    private BlockState otcplus$hasChairAround(ServerLevel level, BlockPos pos) {
        return SeatLookup.spoof(level, pos);
    }
}
