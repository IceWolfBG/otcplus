package com.icewolf.otcplus.mixin.cash;

import com.icewolf.otcplus.cash.Payments;
import com.icewolf.otcplus.review.OrderBenefits;
import java.lang.reflect.Method;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

// Optional integration with Maid Restaurant Business 0.3.8. Only intercept delivery rewards.
@Pseudo
@Mixin(targets="com.icewolf.maidrestaurant.business.core.DeliveryBridge", remap=false)
abstract class MaidPayment {
    @Redirect(method="applyFavorabilityBonus", require=0, at=@At(value="INVOKE",
        target="Ljava/lang/reflect/Method;invoke(Ljava/lang/Object;[Ljava/lang/Object;)Ljava/lang/Object;"))
    private static Object otcplus$tip(Method method, Object receiver, Object[] args, ServerLevel level,
            @Coerce Object maid, ItemStack plate, Player courier) throws ReflectiveOperationException {
        if ("giveCoins".equals(method.getName()) && method.getDeclaringClass().getName().equals("cn.breezeth.ordertocook.util.CoinUtils")
                && args.length == 2 && args[0] instanceof Player && args[1] instanceof Integer amount) {
            CompoundTag order = plate.getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA,net.minecraft.world.item.component.CustomData.EMPTY).copyTag();
            if (order != null && Payments.receipt(level,order,amount,true)) return null;
        }
        return method.invoke(receiver,args);
    }

    @ModifyVariable(method="manuallyGiveReward", require=0, at=@At("HEAD"), argsOnly=true, index=3)
    private static CompoundTag otcplus$meal(CompoundTag order, ServerLevel level) {
        return OrderBenefits.meal(level, order);
    }

    @Redirect(method="manuallyGiveReward", require=0, at=@At(value="INVOKE",
        target="Lcom/icewolf/maidrestaurant/business/core/DeliveryBridge;computeFallbackTip(Lnet/minecraft/server/level/ServerLevel;Z)I"))
    private static int otcplus$customerTip(ServerLevel world, boolean urgent, ServerLevel level,
            Player courier, ItemStack stack, CompoundTag order) {
        return OrderBenefits.rollTip(world, order, urgent, world.isRaining());
    }

    @Redirect(method="manuallyGiveReward", require=0, at=@At(value="INVOKE",
        target="Lcom/icewolf/maidrestaurant/business/core/DeliveryBridge;invokeGiveCoins(Lnet/minecraft/world/entity/player/Player;I)Z"))
    private static boolean otcplus$fallback(Player payee,int coins,ServerLevel level,Player courier,ItemStack stack,CompoundTag order) {
        com.icewolf.otcplus.review.Reviews.delivered(level, order.getString("OrderId"));
        if (Payments.receipt(level,order,coins,false)) return true;
        cn.breezeth.ordertocook.util.CoinUtils.giveCoins(payee,coins);
        return true;
    }
}
