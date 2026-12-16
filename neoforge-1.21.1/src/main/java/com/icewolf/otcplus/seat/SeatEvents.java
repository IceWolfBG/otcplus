package com.icewolf.otcplus.seat;

import cn.breezeth.ordertocook.block.ChairBlock;
import com.icewolf.otcplus.OtcPlus;
import com.icewolf.otcplus.item.OtcPlusItems;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Seat tag interactions: tag a foreign chair, turn it, or clear it.
 *
 * <p>Runs at HIGHEST and cancels outright. Right-clicking a chair means "sit down" almost
 * everywhere, so denying the block's own use is not enough — a chair mod can handle the click
 * itself and seat the player anyway, which is how an earlier version ended up burying its own
 * feedback under the "press shift to dismount" prompt.
 */
@EventBusSubscriber(modid = OtcPlus.MOD_ID, bus = EventBusSubscriber.Bus.GAME)
public final class SeatEvents {
    private SeatEvents() {}

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.isCanceled()) return;

        ItemStack held = event.getItemStack();
        if (held.isEmpty() || !held.is(OtcPlusItems.SEAT_MARKER.get())) return;

        Level level = event.getLevel();
        BlockPos pos = event.getPos();
        BlockState state = level.getBlockState(pos);

        // Clicking thin air while holding a tag should stay silent.
        if (state.isAir()) return;

        boolean otcChair = state.getBlock() instanceof ChairBlock;
        boolean candidate = SeatActions.isSeatCandidate(state);

        // The tag always swallows the click, registrable or not. Letting a non-registrable block
        // keep its own interaction means the player opens a machine or sits down while trying to
        // tag something, which reads as the tag being broken.
        if (!otcChair && !candidate) {
            swallow(event);
            if (level instanceof ServerLevel && event.getEntity() instanceof ServerPlayer player) {
                SeatActions.reportNotASeat(player, state);
            }
            return;
        }

        swallow(event);

        // Server is authoritative; the client already agreed to swallow the click locally.
        if (!(level instanceof ServerLevel serverLevel)) return;
        if (!(event.getEntity() instanceof ServerPlayer player)) return;

        // OTC's own chair needs no tag; say so instead of silently seating the player.
        if (otcChair) {
            SeatActions.reportAlreadySeat(player, state);
            return;
        }

        SeatData data = SeatData.of(serverLevel);
        boolean tagged = data != null && data.get(serverLevel, pos) != null;

        if (player.isShiftKeyDown()) {
            if (tagged) SeatActions.unregister(player, pos);
        } else if (tagged) {
            SeatActions.rotate(player, pos);
        } else {
            SeatActions.register(player, pos);
        }
    }

    @SubscribeEvent
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (event.getLevel() instanceof ServerLevel level) {
            SeatActions.forget(level, event.getPos());
        }
    }

    /**
     * Claims the click for the tag item.
     *
     * <p>Cancelling alone is not enough on NeoForge 1.21.1: useItemOn still runs the block's own
     * interaction afterwards, so the player ends up sitting on the chair we are tagging.
     * TriState.FALSE is 1.21's replacement for 1.20's setUseBlock(Event.Result.DENY).
     */
    private static void swallow(PlayerInteractEvent.RightClickBlock event) {
        event.setUseBlock(TriState.FALSE);
        event.setUseItem(TriState.FALSE);
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            SeatNetwork.syncDimensionTo(player.serverLevel(), player);
        }
    }

    @SubscribeEvent
    public static void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            SeatNetwork.syncDimensionTo(player.serverLevel(), player);
        }
    }
}
