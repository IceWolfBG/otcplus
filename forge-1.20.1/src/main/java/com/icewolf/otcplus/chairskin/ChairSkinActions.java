package com.icewolf.otcplus.chairskin;

import cn.breezeth.ordertocook.block.ChairBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.network.NetworkEvent;

/** Server-side handlers for binding actions. */
public final class ChairSkinActions {
    private ChairSkinActions() {}

    private static boolean isChair(Level level, BlockPos pos) {
        if (level == null) return false;
        BlockState s = level.getBlockState(pos);
        return s.getBlock() instanceof ChairBlock;
    }

    public static void setBinding(ServerPlayer player, BlockPos pos, ChairSkinEntry entry) {
        if (player == null || !isChair(player.level(), pos)) return;
        if (entry == null || !entry.blockExists()) return;
        ServerLevel level = player.serverLevel();
        ChairSkinData data = ChairSkinData.get(level);
        data.set(level, pos, entry);
        ChairSkinNetwork.broadcastSet(level, pos, entry);
    }

    public static void clearBinding(ServerPlayer player, BlockPos pos) {
        if (player == null || !isChair(player.level(), pos)) return;
        ServerLevel level = player.serverLevel();
        ChairSkinData data = ChairSkinData.get(level);
        data.clear(level, pos);
        ChairSkinNetwork.broadcastClear(level, pos);
    }
}
