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
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Seat tag interactions: tag a foreign chair, turn it, or clear it.
 *
 * <p>Runs at HIGHEST and cancels outright. Right-clicking a chair means "sit down" almost
 * everywhere, so denying the block's own use was not enough — a chair mod can handle the click
 * itself and seat the player anyway, which is how the earlier version ended up burying its own
 * feedback under the "press shift to dismount" prompt.
 */
// Forge defaults @Mod.EventBusSubscriber to Dist.CLIENT only. In singleplayer that happens to
// work because the integrated server shares the JVM, but on a dedicated server the class would
// never register and tagging, rotation, break cleanup and login sync would all be dead.
@Mod.EventBusSubscriber(modid = OtcPlus.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE,
        value = {Dist.CLIENT, Dist.DEDICATED_SERVER})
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

    /** Claims the click for the tag item so the block's own right-click never fires. */
    private static void swallow(PlayerInteractEvent.RightClickBlock event) {
        event.setUseBlock(Event.Result.DENY);
        event.setUseItem(Event.Result.DENY);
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
