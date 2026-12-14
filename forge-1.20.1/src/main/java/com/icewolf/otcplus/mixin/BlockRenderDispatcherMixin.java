package com.icewolf.otcplus.mixin;

import com.icewolf.otcplus.chairskin.ChairSkinRender;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Vanilla render path: swap the chair BlockState by position inside the 7-arg
 * renderBatched (which delegates to the 9-arg Forge overload). The 7-arg signature
 * has exactly one BlockState and one BlockPos, so @ModifyVariable without an index
 * matches by type. Embeddium bypasses this path; a separate optional mixin handles it.
 */
@Mixin(BlockRenderDispatcher.class)
public abstract class BlockRenderDispatcherMixin {
    /** Set by the pos-capture injector, read by the state-swap injector below. */
    private BlockPos otcplus$lastPos;

    @ModifyVariable(method = "renderBatched", at = @At("HEAD"), argsOnly = true)
    private BlockPos otcplus$capturePos(BlockPos pos) {
        this.otcplus$lastPos = pos;
        return pos;
    }

    @ModifyVariable(method = "renderBatched", at = @At("HEAD"), argsOnly = true)
    private BlockState otcplus$swapChairState(BlockState state) {
        BlockState target = ChairSkinRender.targetState(state, this.otcplus$lastPos);
        return target != null ? target : state;
    }
}
