package com.icewolf.otcplus.seat;

import cn.breezeth.ordertocook.block.ChairBlock;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Server-side seat registration, rotation and deregistration. */
public final class SeatActions {
    private SeatActions() {}

    /** Block ids from other mods are usually descriptive English, so id matching is enough here. */
    private static final String[] SEAT_KEYWORDS = {
            "chair", "stool", "bench", "seat",
            "sofa", "couch", "settee"
    };

    public static boolean isSeatCandidate(BlockState state) {
        if (state.isAir()) return false;
        if (state.getBlock() instanceof ChairBlock) return false;
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        String path = id.getPath();
        for (String keyword : SEAT_KEYWORDS) {
            if (path.contains(keyword)) return true;
        }
        return false;
    }

    public static boolean isRegistered(Level level, BlockPos pos) {
        SeatData data = SeatData.of(level);
        return data != null && data.get(level, pos) != null;
    }

    /** Horizontal facing the block currently has, normalised to OTC's 0..3 convention. */
    public static int facingOf(BlockState state) {
        Direction direction = state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)
                ? state.getValue(BlockStateProperties.HORIZONTAL_FACING)
                : Direction.NORTH;
        return direction.get2DDataValue() & 3;
    }

    public static boolean register(ServerPlayer player, BlockPos pos) {
        if (player == null) return false;
        ServerLevel level = player.serverLevel();
        if (level == null || !level.isLoaded(pos)) return false;

        BlockState state = level.getBlockState(pos);
        if (!isSeatCandidate(state)) return false;

        SeatData data = SeatData.of(level);
        if (data == null) return false;
        if (data.get(level, pos) != null) return false;

        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        float surface = SeatLookup.seatSurface(state);
        int facing = facingOf(state);
        data.put(level, pos, new SeatRecord(id, state.getBlock(), facing, surface));
        SeatNetwork.broadcastSet(level, pos, facing, surface);

        feedback(player, "otcplus.seat.registered", state.getBlock().getName());
        return true;
    }

    public static boolean unregister(ServerPlayer player, BlockPos pos) {
        if (player == null) return false;
        ServerLevel level = player.serverLevel();
        if (level == null) return false;

        SeatData data = SeatData.of(level);
        if (data == null || data.get(level, pos) == null) return false;

        // A customer may be sitting here; let it stand up before the seat stops existing.
        SeatCleanup.evictOccupants(level, pos);
        data.remove(level, pos);
        SeatNetwork.broadcastClear(level, pos);

        feedback(player, "otcplus.seat.removed", level.getBlockState(pos).getBlock().getName());
        return true;
    }

    /**
     * Turns where customers sit by 90 degrees. Only affects future sittings, so the customer
     * currently on the chair is left alone instead of being bounced out and re-seated.
     */
    public static boolean rotate(ServerPlayer player, BlockPos pos) {
        if (player == null) return false;
        ServerLevel level = player.serverLevel();
        if (level == null) return false;

        SeatData data = SeatData.of(level);
        if (data == null) return false;

        SeatRecord record = data.get(level, pos);
        if (record == null) return false;

        int next = (record.normalizedFacing() + 1) & 3;
        data.put(level, pos, record.withFacing(next));
        SeatNetwork.broadcastSet(level, pos, next, record.seatSurface());

        feedback(player, "otcplus.seat.facing", directionName(next));
        return true;
    }

    /** Silent removal used when the block itself is gone. */
    public static void forget(Level level, BlockPos pos) {
        SeatData data = SeatData.of(level);
        if (data == null) return;
        if (data.get(level, pos) == null) return;

        data.remove(level, pos);
        // Clients keep their own copy for the outline overlay; without this the frame stays on
        // screen after the chair is broken.
        if (level instanceof ServerLevel serverLevel) {
            SeatNetwork.broadcastClear(serverLevel, pos);
        }
    }

    public static void reportNotASeat(ServerPlayer player, BlockState state) {
        feedback(player, "otcplus.seat.not_a_seat", state.getBlock().getName());
    }

    public static void reportAlreadySeat(ServerPlayer player, BlockState state) {
        feedback(player, "otcplus.seat.already_seat", state.getBlock().getName());
    }

    private static Component directionName(int facing) {
        Direction direction = Direction.from2DDataValue(facing & 3);
        return Component.translatable("otcplus.seat.dir." + direction.getSerializedName());
    }

    /**
     * Action bar: tagging cancels the chair's own right-click, so the "press shift to dismount"
     * line never appears and will not overwrite this.
     */
    private static void feedback(ServerPlayer player, String key, Component subject) {
        player.displayClientMessage(
                Component.translatable(key, subject.copy().withStyle(ChatFormatting.AQUA))
                        .withStyle(ChatFormatting.GRAY),
                true);
    }
}
