package com.icewolf.otcplus.review;

import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import com.icewolf.otcplus.OtcPlus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = OtcPlus.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE,
        value = {Dist.CLIENT, Dist.DEDICATED_SERVER})
public final class ReviewEvents {
    @SubscribeEvent
    public static void commands(net.minecraftforge.event.RegisterCommandsEvent event) {
        ReviewCommands.register(event.getDispatcher());
    }

    @SubscribeEvent
    public static void open(net.minecraftforge.event.entity.player.PlayerContainerEvent.Open event) {
        if (event.getEntity() instanceof ServerPlayer p) Reviews.syncMenu(p, event.getContainer(), -1);
    }

    @SubscribeEvent
    public static void track(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer p) Reviews.track(p, event.getTarget());
    }

    @SubscribeEvent
    public static void leave(net.minecraftforge.event.entity.EntityLeaveLevelEvent event) {
        Reviews.removed(event.getEntity());
    }

    @SubscribeEvent
    public static void tick(TickEvent.LevelTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.level instanceof ServerLevel level) Reviews.tick(level);
    }
}
