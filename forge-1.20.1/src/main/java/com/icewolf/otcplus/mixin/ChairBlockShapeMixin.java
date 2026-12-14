package com.icewolf.otcplus.mixin;

import com.icewolf.otcplus.chairskin.ChairSkinShape;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Overrides the chair's visual & collision shape with the bound block's shape. */
@Mixin(cn.breezeth.ordertocook.block.ChairBlock.class)
public abstract class ChairBlockShapeMixin {
    // OTC ships in SRG names: getShape=m_5940_, getCollisionShape=m_5939_.
    @Inject(method = "m_5940_", at = @At("HEAD"), cancellable = true, remap = false)
    private void otcplus$swapVisualShape(BlockState state, BlockGetter level, BlockPos pos,
                                         CollisionContext context, CallbackInfoReturnable<VoxelShape> cir) {
        BlockState target = ChairSkinShape.targetState(state, level, pos);
        if (target != null) {
            cir.setReturnValue(target.getShape(level, pos, context));
        }
    }

    @Inject(method = "m_5939_", at = @At("HEAD"), cancellable = true, remap = false)
    private void otcplus$swapCollisionShape(BlockState state, BlockGetter level, BlockPos pos,
                                            CollisionContext context, CallbackInfoReturnable<VoxelShape> cir) {
        BlockState target = ChairSkinShape.targetState(state, level, pos);
        if (target != null) {
            cir.setReturnValue(target.getCollisionShape(level, pos, context));
        }
    }
}
