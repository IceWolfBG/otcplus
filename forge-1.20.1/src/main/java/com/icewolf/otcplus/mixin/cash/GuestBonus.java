package com.icewolf.otcplus.mixin.cash;

import com.icewolf.otcplus.cash.Payments;
import java.util.UUID;
import cn.breezeth.ordertocook.core.OrderNpcManager.PendingBoomBonusData;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets="cn.breezeth.ordertocook.core.OrderNpcManager", remap=false)
abstract class GuestBonus {
    @Shadow @Final private static ConcurrentHashMap<UUID, PendingBoomBonusData> pendingTouhouBoomBonuses;
    @Unique private static final ThreadLocal<Integer> register$machine = new ThreadLocal<>();

    // The source removes the guest's record before paying the player.
    @Inject(method="grantPendingTouhouBoomBonus", at=@At("HEAD"))
    private static void register$read(ServerLevel world, UUID guest, CallbackInfo ci) {
        var entry = pendingTouhouBoomBonuses.get(guest);
        register$machine.set(entry == null ? 0 : entry.machineId());
    }

    @Inject(method="grantPendingTouhouBoomBonus", at=@At("RETURN"))
    private static void register$clear(ServerLevel world, UUID guest, CallbackInfo ci) {
        register$machine.remove();
    }

    @Redirect(method="grantPendingTouhouBoomBonus", at=@At(value="INVOKE", target=Payments.PAY))
    private static void register$bonus(Player player, int amount, ServerLevel world, UUID guest) {
        Payments.route(world, register$machine.get(), player, amount, true);
    }
}
