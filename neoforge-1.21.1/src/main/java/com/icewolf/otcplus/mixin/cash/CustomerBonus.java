package com.icewolf.otcplus.mixin.cash;

import com.icewolf.otcplus.cash.Payments;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

@Pseudo
@Mixin(targets="cn.breezeth.ordertocook.entity.CustomerEntity", remap=false)
abstract class CustomerBonus {
    @Shadow private int pendingBoomMachineId;

    @Redirect(method="grantPendingBoomBonus", at=@At(value="INVOKE", target=Payments.PAY))
    private void register$bonus(Player player, int amount, ServerLevel world) {
        Payments.route(world, pendingBoomMachineId, player, amount, true);
    }
}
