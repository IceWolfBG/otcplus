package com.icewolf.otcplus.cash;

import com.icewolf.otcplus.OtcPlus;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = OtcPlus.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE,
        value = {Dist.CLIENT, Dist.DEDICATED_SERVER})
public final class StaffEvents {
    @SubscribeEvent
    public static void interact(PlayerInteractEvent.RightClickBlock e) {
        if (e.isCanceled() || !(e.getEntity() instanceof ServerPlayer p) || p.isSpectator()
                || e.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND || !e.getItemStack().isEmpty()) return;
        if (!(e.getLevel().getBlockEntity(e.getPos()) instanceof cn.breezeth.ordertocook.block.entity.OrderMachineBlockEntity machine)) return;
        var shop = Ledger.get(p.serverLevel()).lookup(machine.getMachineId());
        if (shop == null || shop.terminal == null) return;
        var account = shop.people.get(p.getUUID());
        if (account != null && !account.retired) return;
        String message = "空手潜行右键申请加入餐厅";
        if (p.isShiftKeyDown()) {
            message = shop.apply(p.getUUID(), p.getGameProfile().getName());
            e.setCancellationResult(InteractionResult.SUCCESS);
            e.setCanceled(true);
        }
        p.displayClientMessage(net.minecraft.network.chat.Component.literal(message),true);
    }
}
