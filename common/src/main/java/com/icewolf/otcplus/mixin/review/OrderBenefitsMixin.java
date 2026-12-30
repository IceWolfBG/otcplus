package com.icewolf.otcplus.mixin.review;

import cn.breezeth.ordertocook.config.ModConfig;
import cn.breezeth.ordertocook.item.TakeoutBagItem;
import com.icewolf.otcplus.review.OrderBenefits;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;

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

    // Warmth boosts the tip amount rather than its probability. OTC rolls takeout tips
    // straight from ModConfig min/max, so scale those bounds for each delivery method.
    @Redirect(method = {"trySubmitDelivery", "settleDirectly"}, require = 2, at = @At(value = "FIELD",
            target = "Lcn/breezeth/ordertocook/config/ModConfig;tipMin:I", opcode = Opcodes.GETFIELD))
    private static int otcplus$tipMin(ModConfig cfg, ServerLevel world, Player player, ItemStack stack, CompoundTag order) {
        return OrderBenefits.tipBound(world, order, cfg.tipMin);
    }

    @Redirect(method = {"trySubmitDelivery", "settleDirectly"}, require = 2, at = @At(value = "FIELD",
            target = "Lcn/breezeth/ordertocook/config/ModConfig;tipMax:I", opcode = Opcodes.GETFIELD))
    private static int otcplus$tipMax(ModConfig cfg, ServerLevel world, Player player, ItemStack stack, CompoundTag order) {
        return OrderBenefits.tipBound(world, order, cfg.tipMax);
    }

    @Redirect(method = {"trySubmitDelivery", "settleDirectly"}, require = 2, at = @At(value = "FIELD",
            target = "Lcn/breezeth/ordertocook/config/ModConfig;rainTipMin:I", opcode = Opcodes.GETFIELD))
    private static int otcplus$rainTipMin(ModConfig cfg, ServerLevel world, Player player, ItemStack stack, CompoundTag order) {
        return OrderBenefits.tipBound(world, order, cfg.rainTipMin);
    }

    @Redirect(method = {"trySubmitDelivery", "settleDirectly"}, require = 2, at = @At(value = "FIELD",
            target = "Lcn/breezeth/ordertocook/config/ModConfig;rainTipMax:I", opcode = Opcodes.GETFIELD))
    private static int otcplus$rainTipMax(ModConfig cfg, ServerLevel world, Player player, ItemStack stack, CompoundTag order) {
        return OrderBenefits.tipBound(world, order, cfg.rainTipMax);
    }

    @Redirect(method = "completeDelivery", require = 1, at = @At(value = "FIELD",
            target = "Lcn/breezeth/ordertocook/config/ModConfig;tipMin:I", opcode = Opcodes.GETFIELD))
    private static int otcplus$completeTipMin(ModConfig cfg, ServerLevel world, Player player, ItemStack stack,
                                              CompoundTag order, Entity target) {
        return OrderBenefits.tipBound(world, order, cfg.tipMin);
    }

    @Redirect(method = "completeDelivery", require = 1, at = @At(value = "FIELD",
            target = "Lcn/breezeth/ordertocook/config/ModConfig;tipMax:I", opcode = Opcodes.GETFIELD))
    private static int otcplus$completeTipMax(ModConfig cfg, ServerLevel world, Player player, ItemStack stack,
                                              CompoundTag order, Entity target) {
        return OrderBenefits.tipBound(world, order, cfg.tipMax);
    }

    @Redirect(method = "completeDelivery", require = 1, at = @At(value = "FIELD",
            target = "Lcn/breezeth/ordertocook/config/ModConfig;rainTipMin:I", opcode = Opcodes.GETFIELD))
    private static int otcplus$completeRainTipMin(ModConfig cfg, ServerLevel world, Player player, ItemStack stack,
                                                  CompoundTag order, Entity target) {
        return OrderBenefits.tipBound(world, order, cfg.rainTipMin);
    }

    @Redirect(method = "completeDelivery", require = 1, at = @At(value = "FIELD",
            target = "Lcn/breezeth/ordertocook/config/ModConfig;rainTipMax:I", opcode = Opcodes.GETFIELD))
    private static int otcplus$completeRainTipMax(ModConfig cfg, ServerLevel world, Player player, ItemStack stack,
                                                  CompoundTag order, Entity target) {
        return OrderBenefits.tipBound(world, order, cfg.rainTipMax);
    }
}
