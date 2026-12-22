package com.icewolf.otcplus.review;

import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import com.icewolf.otcplus.OtcPlus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

@EventBusSubscriber(modid = OtcPlus.MOD_ID, bus = EventBusSubscriber.Bus.GAME)
public final class ReviewEvents {
    @SubscribeEvent
    public static void commands(net.neoforged.neoforge.event.RegisterCommandsEvent event) {
        ReviewCommands.register(event.getDispatcher());
    }

    @SubscribeEvent
    public static void open(net.neoforged.neoforge.event.entity.player.PlayerContainerEvent.Open event) {
        if (event.getEntity() instanceof ServerPlayer p) Reviews.syncMenu(p, event.getContainer(), -1);
    }

    @SubscribeEvent
    public static void track(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer p) Reviews.track(p, event.getTarget());
    }

    @SubscribeEvent
    public static void leave(net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent event) {
        Reviews.removed(event.getEntity());
    }

    @SubscribeEvent
    public static void tick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level) Reviews.tick(level);
    }
}
