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

@Mixin(value = CustomerEntity.class, remap = false)
abstract class EarlyPlate {
    @Inject(method = "startInterruptedEatScaleAnimation", at = @At("HEAD"))
    private void otcplus$early(CallbackInfo ci) {
        Reviews.interrupted((CustomerEntity)(Object)this);
    }
}
