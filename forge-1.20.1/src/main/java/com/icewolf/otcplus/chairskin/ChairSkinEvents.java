package com.icewolf.otcplus.chairskin;

import cn.breezeth.ordertocook.block.ChairBlock;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Retired appearance-swapping module.
 *
 * <p>Disabled rather than deleted: replacing an OTC chair with a foreign block made that chair a
 * free source of the other mod's block, which needs break/drop/loot interception to close. The
 * seat-tagging module supersedes it. Kept for reference in case the feature returns with a proper
 * economy guard.
 *
 * <p>Deliberately left without {@code @Mod.EventBusSubscriber}: Forge would register it and it
 * would start intercepting axe clicks again.
 */
public final class ChairSkinEvents {
    private ChairSkinEvents() {}

    /** Client-only: open the config GUI when an axe right-clicks a chair. */
    public static final class Client {
        @SubscribeEvent
        public static void onRightClick(net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickBlock ev) {
            Level level = ev.getLevel();
            BlockPos pos = ev.getPos();
            Player player = ev.getEntity();
            if (level == null || !(level.getBlockState(pos).getBlock() instanceof ChairBlock)) return;

            ItemStack held = player.getItemInHand(ev.getHand());
            if (!held.is(ItemTags.AXES)) return;

            ev.setCanceled(true);
            ev.setCancellationResult(net.minecraft.world.InteractionResult.CONSUME);

            if (player.isShiftKeyDown()) {
                // Sneak + axe: clear the binding.
                ChairSkinNetwork.sendTo(new ChairSkinNetwork.ClearBindingC2S(pos));
            } else {
                Minecraft.getInstance().setScreen(
                        new com.icewolf.otcplus.client.ChairSkinScreen(pos));
            }
        }

        /** Forward the target furniture's BlockEntityRenderer (e.g. bar stool seat). */
        @SubscribeEvent
        public static void onRenderLevelStage(RenderLevelStageEvent ev) {
            com.icewolf.otcplus.client.ChairSkinBerSupport.renderWorld(ev);
        }
    }

    /** Server side: stop the chair's own use() (sit) when an axe is used, so the GUI works. */
    @SubscribeEvent
    public static void onRightClickServer(net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickBlock ev) {
        Level level = ev.getLevel();
        if (level == null || level.isClientSide) return;
        BlockPos pos = ev.getPos();
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof ChairBlock)) return;
        ItemStack held = ev.getEntity().getItemInHand(ev.getHand());
        if (!held.is(ItemTags.AXES)) return;
        // Cancel the vanilla chair sit interaction; the client opens the GUI.
        ev.setCanceled(true);
        ev.setCancellationResult(net.minecraft.world.InteractionResult.CONSUME);
    }

    /** Clean up the saved binding when the chair is broken or replaced. */
    @SubscribeEvent
    public static void onBlockBreak(BlockEvent.BreakEvent ev) {
        if (!(ev.getLevel() instanceof ServerLevel serverLevel)) return;
        BlockPos pos = ev.getPos();
        if (!(ev.getState().getBlock() instanceof ChairBlock)) return;
        ChairSkinData data = ChairSkinData.get(serverLevel);
        data.clear(serverLevel, pos);
        ChairSkinNetwork.broadcastClear(serverLevel, pos);
    }

    /** Sync all bindings to a player when they log in / change dimension. */
    @SubscribeEvent
    public static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent ev) {
        if (!(ev.getEntity() instanceof ServerPlayer sp)) return;
        ChairSkinNetwork.syncDimensionTo(sp.serverLevel(), sp);
    }

    @SubscribeEvent
    public static void onDimensionChange(PlayerEvent.PlayerChangedDimensionEvent ev) {
        if (!(ev.getEntity() instanceof ServerPlayer sp)) return;
        ChairSkinNetwork.syncDimensionTo(sp.serverLevel(), sp);
    }
}
