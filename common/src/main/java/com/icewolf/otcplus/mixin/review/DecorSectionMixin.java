package com.icewolf.otcplus.mixin.review;

import com.icewolf.otcplus.review.DecorCacheRevisions;
import com.icewolf.otcplus.review.DecorSectionHolder;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Adds a per-section cache slot for the atmosphere decoration scanner and drops it whenever a
 * block state in that section changes. Works on both the server and client level.
 */
@Mixin(LevelChunkSection.class)
abstract class DecorSectionMixin implements DecorSectionHolder {
    @Unique
    private Object otcplus$decorCache;

    @Override
    public Object otcplus$decorCache() {
        return otcplus$decorCache;
    }

    @Override
    public void otcplus$setDecorCache(Object cache) {
        this.otcplus$decorCache = cache;
    }

    @Inject(method = "setBlockState(IIILnet/minecraft/world/level/block/state/BlockState;Z)Lnet/minecraft/world/level/block/state/BlockState;",
            at = @At("HEAD"))
    private void otcplus$invalidateDecorCache(int x, int y, int z, BlockState state, boolean useLocks,
                                              CallbackInfoReturnable<BlockState> cir) {
        if (this.otcplus$decorCache != null) {
            this.otcplus$decorCache = null;
            DecorCacheRevisions.bump();
        } else if (!state.isAir()) {
            // A previously empty section was not cached by the scanner, but placing decor into
            // it still changes the window signature of any nearby seat.
            DecorCacheRevisions.bump();
        }
    }
}