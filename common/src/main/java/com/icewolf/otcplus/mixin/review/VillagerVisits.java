package com.icewolf.otcplus.mixin.review;

import cn.breezeth.ordertocook.block.entity.OrderMachineBlockEntity;
import com.icewolf.otcplus.review.Reviews;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Item;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Pseudo
@Mixin(targets = "com.icewolf.otcvillager.Villagers", remap = false)
abstract class VillagerVisits {
    @Inject(method = "seatNow", at = @At("RETURN"), require = 0)
    private static void otcplus$seat(ServerLevel world, Villager guest, BlockPos chair,
                                    OrderMachineBlockEntity machine, CallbackInfoReturnable<Boolean> result) {
        if (result.getReturnValueZ()) Reviews.villager(world, guest, machine);
    }

    @Inject(method = "rewriteFoodList", at = @At("TAIL"), require = 0)
    private static void otcplus$foods(ServerLevel world, CompoundTag order, int target, List<Item> menu, CallbackInfo ci) {
        Reviews.adjusted(world, order);
    }

    @Inject(method = "release", at = @At("HEAD"), require = 0)
    private static void otcplus$leave(ServerLevel world, Villager guest, @Coerce Object entry,
                                     boolean completed, String reason, CallbackInfo ci) {
        Reviews.release(world, guest, reason);
    }
}
