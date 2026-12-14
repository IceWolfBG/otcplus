package com.icewolf.otcplus.chairskin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Resolves the collision/visual shape state from the authoritative source for this side. */
public final class ChairSkinShape {
    private ChairSkinShape() {}

    public static BlockState targetState(BlockState state, BlockGetter level, BlockPos pos) {
        if (state == null || level == null) return null;
        ChairSkinEntry entry;
        if (level instanceof ServerLevel serverLevel) {
            entry = ChairSkinData.get(serverLevel).get(serverLevel, pos);
        } else if (level instanceof Level clientLevel && clientLevel.isClientSide) {
            entry = ChairSkinClientCache.get(clientLevel, pos);
        } else {
            return null;
        }
        return ChairSkinState.resolve(state, entry);
    }
}
