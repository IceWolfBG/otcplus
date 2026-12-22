package com.icewolf.otcplus.mixin.review;

import cn.breezeth.ordertocook.item.TakeoutBagItem;
import com.icewolf.otcplus.review.OrderBenefits;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(value = TakeoutBagItem.class, remap = false)
abstract class OrderBenefitsMixin {
    // All three OTC 1.3.6 methods receive the NBT as the fourth argument.
    @ModifyVariable(method = {"trySubmitDelivery", "completeDelivery", "settleDirectly"},
            at = @At("HEAD"), argsOnly = true, index = 3, require = 3)
    private static CompoundTag otcplus$meal(CompoundTag order, ServerLevel world) {
        return OrderBenefits.meal(world, order);
    }

    // Modify the probability before OTC's one random draw, including its Easter egg path.
    @ModifyVariable(method = {"trySubmitDelivery", "completeDelivery", "settleDirectly"},
            at = @At("STORE"), ordinal = 0, require = 3, allow = 3)
    private static double otcplus$chance(double chance, ServerLevel world, Player player, ItemStack stack, CompoundTag order) {
        return OrderBenefits.chance(world, order, chance);
    }
}
