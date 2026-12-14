package com.icewolf.otcplus.chairskin;

import cn.breezeth.ordertocook.block.ChairBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** Render-time resolution: reads the client cache by position and returns target state. */
public final class ChairSkinRender {
    private ChairSkinRender() {}

    /** Returns the replacement state for this chair at this pos, or null to keep original. */
    public static BlockState targetState(BlockState state, BlockPos pos) {
        // Fast path: chunk meshing visits thousands of blocks, skip non-chairs immediately.
        if (state == null || pos == null || !(state.getBlock() instanceof ChairBlock)) return null;
        ChairSkinEntry entry = ChairSkinClientCache.getClientSide(pos.asLong());
        if (entry == null) return null;
        return ChairSkinState.resolve(state, entry);
    }
}
