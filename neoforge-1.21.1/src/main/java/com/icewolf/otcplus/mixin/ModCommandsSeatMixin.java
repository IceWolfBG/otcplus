package com.icewolf.otcplus.mixin;

import cn.breezeth.ordertocook.command.ModCommands;
import com.icewolf.otcplus.seat.SableSeats;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Dev commands (/ordertocook newnpc) search for the nearest order machine around the player.
 * On a Sable structure the player stands in world coordinates while the machine block lives in
 * the structure's plot, so the search finds nothing. Scanning from the plot position fixes it.
 */
@Mixin(value = ModCommands.class, remap = false)
public abstract class ModCommandsSeatMixin {

    @Redirect(method = "findNearestMachine",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/server/level/ServerPlayer;blockPosition()Lnet/minecraft/core/BlockPos;"))
    private static BlockPos otcplus$scanOrigin(ServerPlayer player) {
        return SableSeats.scanOrigin(player, player.blockPosition());
    }
}
