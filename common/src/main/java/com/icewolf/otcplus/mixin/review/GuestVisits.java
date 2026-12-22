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

@Mixin(value = OrderNpcManager.class, remap = false)
abstract class GuestVisits {
    @Inject(method = "setupWalkInTeam", at = @At("TAIL"))
    private static void otcplus$walkIn(ServerLevel world, LivingEntity guest, CallbackInfo ci) {
        Reviews.walkIn(world, guest);
    }

    @Inject(method = "tagNpc(Lnet/minecraft/world/entity/player/Player;Ljava/lang/String;JJLnet/minecraft/world/entity/LivingEntity;)V",
            at = @At("HEAD"))
    private static void otcplus$greet(Player player, String id, long tick, long sys, LivingEntity guest, CallbackInfo ci) {
        Reviews.greet(guest, id, tick);
    }

    @Inject(method = "despawnEntity", at = @At("HEAD"))
    private static void otcplus$depart(ServerLevel world, Player player, String id, LivingEntity guest,
                                       OrderNpcManager.DespawnReason reason, CallbackInfo ci) {
        Reviews.departure(world, guest, id, reason == OrderNpcManager.DespawnReason.EXPIRED);
    }

    @Inject(method = "finishAnimatedDeparture", at = @At("HEAD"))
    private static void otcplus$finish(ServerLevel world, CustomerEntity guest, CallbackInfo ci) {
        Reviews.departure(world, guest, "", false);
    }

    @ModifyArg(method = "interruptTouhouMaidEatingNear", index = 0, at = @At(value = "INVOKE",
            target = "Lcn/breezeth/ordertocook/core/OrderNpcManager;clearTouhouCompletionTags(Lnet/minecraft/world/entity/Entity;)V"))
    private static Entity otcplus$earlyMaid(Entity guest) {
        Reviews.interrupted(guest);
        return guest;
    }
}
