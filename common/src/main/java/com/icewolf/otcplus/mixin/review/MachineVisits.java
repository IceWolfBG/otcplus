package com.icewolf.otcplus.mixin.review;

import cn.breezeth.ordertocook.core.OrderNpcManager;
import cn.breezeth.ordertocook.entity.CustomerEntity;
import com.icewolf.otcplus.review.Reviews;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import cn.breezeth.ordertocook.core.NormalOrderNpcManager;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;

@Mixin(value = NormalOrderNpcManager.class, remap = false)
abstract class MachineVisits {
    // Only executed after a real customer has spawned. Covers auto-accept too.
    @Redirect(method = "spawn", at = @At(value = "INVOKE",
            target = "Lcn/breezeth/ordertocook/core/OrderNpcManager;tagNpc(Lnet/minecraft/world/entity/player/Player;Ljava/lang/String;JJLnet/minecraft/world/entity/LivingEntity;)V"))
    private static void otcplus$start(Player owner, String id, long expiry, long clock, LivingEntity guest,
                                      ServerLevel world, Player player, BlockPos pos, String order,
                                      String name, long tick, long sys, CompoundTag data) {
        OrderNpcManager.tagNpc(owner, id, expiry, clock, guest);
        Reviews.machine(world, guest, pos, id, expiry, data);
    }
}
