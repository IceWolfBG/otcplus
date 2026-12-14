package com.icewolf.otcplus.mixin;

import com.icewolf.otcplus.chairskin.ChairSkinRender;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.model.data.ModelData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Embeddium/Sodium render path (optional). BlockRenderContext.update() writes the
 * current pos/state/model/renderLayer into fields, then renderModel() reads them:
 * state -> colour provider, renderLayer -> material buffer, model -> geometry.
 * All of them must be swapped together, or a cutout model rendered with the
 * chair's solid layer loses its alpha faces (e.g. Kaleidoscope Tavern bar stools
 * show only the base pillar). Sodium classes are not obfuscated, so remap=false.
 */
@Mixin(targets = "me.jellysquid.mods.sodium.client.render.chunk.compile.pipeline.BlockRenderContext", remap = false)
public abstract class EmbeddiumBlockRenderMixin {
    @Shadow(remap = false) private BlockPos.MutableBlockPos pos;
    @Shadow(remap = false) private BlockState state;
    @Shadow(remap = false) private BakedModel model;
    @Shadow(remap = false) private RenderType renderLayer;
    @Shadow(remap = false) private ModelData modelData;

    @Inject(method = "update", at = @At("RETURN"), remap = false)
    private void otcplus$swapEmbeddiumRender(CallbackInfo ci) {
        BlockState target = ChairSkinRender.targetState(this.state, this.pos);
        if (target == null) return;
        this.state = target;
        this.model = Minecraft.getInstance().getBlockRenderer().getBlockModel(target);
        this.renderLayer = ItemBlockRenderTypes.getChunkRenderType(target);
        this.modelData = ModelData.EMPTY;
    }
}
