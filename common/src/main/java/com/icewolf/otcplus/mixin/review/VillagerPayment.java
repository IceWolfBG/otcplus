package com.icewolf.otcplus.mixin.review;

import cn.breezeth.ordertocook.util.CoinUtils;
import cn.breezeth.ordertocook.util.DataCompat;
import com.icewolf.otcplus.cash.Payments;
import com.icewolf.otcplus.review.OrderBenefits;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets = "com.icewolf.otcvillager.Settlement", remap = false)
abstract class VillagerPayment {
    @Redirect(method = "tryHandle", require = 0, at = @At(value = "INVOKE",
            target = "Lcn/breezeth/ordertocook/util/DataCompat;copy(Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/nbt/CompoundTag;"))
    private static CompoundTag otcplus$meal(ItemStack stack, ServerLevel world) {
        return OrderBenefits.meal(world, DataCompat.copy(stack));
    }

    @Redirect(method = "tryHandle", require = 0, at = @At(value = "INVOKE",
            target = "Lcom/icewolf/otcvillager/Settlement;rollTip(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Z)I"))
    private static int otcplus$tip(ServerLevel level, BlockPos pos, boolean urgent,
                                    ServerLevel world, Player player, ItemStack stack) {
        return OrderBenefits.rollTip(level, DataCompat.copy(stack), urgent, level.isRainingAt(pos));
    }

    @Redirect(method = "tryHandle", require = 0, at = @At(value = "INVOKE", target = Payments.PAY))
    private static void otcplus$pay(Player payee, int coins, ServerLevel world, Player player, ItemStack stack) {
        CompoundTag order = OrderBenefits.meal(world, DataCompat.copy(stack));
        if (order == null || !Payments.receipt(world, order, coins, false)) CoinUtils.giveCoins(payee, coins);
    }
}
