package com.icewolf.otcplus.mixin.review;

import cn.breezeth.ordertocook.block.entity.TakeoutBoxBlockEntity;
import com.icewolf.otcplus.review.MaidUpgrades;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(value = TakeoutBoxBlockEntity.class, remap = false)
abstract class MaidPackaging {
    // A saving still needs a real supply. Let OTC run its exact extraction as a simulation.
    @ModifyArg(method = "tryConsumeOnePaper", index = 5, require = 0, at = @At(value = "INVOKE",
            target = "Lcn/breezeth/ordertocook/api/RestaurantSupplyCompatApi;extractNearby(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;ILcn/breezeth/ordertocook/api/RestaurantSupplyCompatApi$SupplyType;IZ)I"))
    private boolean otcplus$saveLeather(boolean simulate) {
        return simulate || MaidUpgrades.active(this);
    }
}
