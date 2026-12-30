package com.icewolf.otcplus.mixin.review;

import cn.breezeth.ordertocook.block.entity.OrderMachineBlockEntity;
import com.icewolf.otcplus.review.Reviews;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Applies restaurant star traffic without changing OTC's service or expiry rules. */
@Mixin(value = OrderMachineBlockEntity.class, remap = false)
abstract class StarTraffic {
    @ModifyVariable(method = "trySpawnWalkIn", at = @At("STORE"), ordinal = 0)
    private double otcplus$starTraffic(double base) {
        OrderMachineBlockEntity machine = (OrderMachineBlockEntity)(Object)this;
        return machine.getLevel() instanceof ServerLevel world
                ? Reviews.walkInChance(world, machine.getBlockPos(), base)
                : base;
    }
}
