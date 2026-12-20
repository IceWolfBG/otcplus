package com.icewolf.otcplus.mixin.cash;

import com.icewolf.otcplus.cash.Payments;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

// Only redirect the actual payouts, never the change given back after purchases.
@Pseudo
@Mixin(targets="cn.breezeth.ordertocook.item.TakeoutBagItem", remap=false)
abstract class OrderPayment {
    @Redirect(method={"trySubmitDelivery", "settleDirectly"}, at=@At(value="INVOKE", target=Payments.PAY), require=2)
    private static void register$submit(Player payee, int coins, ServerLevel world, Player player,
                                        ItemStack stack, CompoundTag order) {
        if (!Payments.receipt(world,order,coins,false)) cn.breezeth.ordertocook.util.CoinUtils.giveCoins(payee,coins);
    }

    @Redirect(method="completeDelivery", at=@At(value="INVOKE", target=Payments.PAY))
    private static void register$deliver(Player payee, int coins, ServerLevel world, Player player,
                                         ItemStack stack, CompoundTag order, Entity customer) {
        if (!Payments.receipt(world,order,coins,false)) cn.breezeth.ordertocook.util.CoinUtils.giveCoins(payee,coins);
    }
}
