package com.icewolf.otcplus.client;

import cn.breezeth.ordertocook.block.ChairBlock;
import com.icewolf.otcplus.chairskin.ChairSkinClientCache;
import com.icewolf.otcplus.chairskin.ChairSkinEntry;
import com.icewolf.otcplus.chairskin.ChairSkinState;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;

/**
 * Forwards BlockEntityRenderer output of the target block onto a skinned OTC chair.
 *
 * Some furniture (e.g. Kaleidoscope Tavern bar stools) is only half a block model:
 * the base pillar is in the block model, while the seat/back is drawn by a BER
 * using an entity model and a separate entity texture. Swapping only the block
 * model therefore loses the seat. This class renders that BER with a throwaway
 * proxy BlockEntity at the chair position, both in the world and in the GUI preview.
 */
public final class ChairSkinBerSupport {
    private ChairSkinBerSupport() {}

    private static final int MAX_DISTANCE_SQ = 96 * 96;
    private static final Map<Long, Proxy> PROXIES = new HashMap<>();

    private record Proxy(ChairSkinEntry entry, BlockState target, BlockEntity be) {}

    public static void clearCache() {
        PROXIES.clear();
    }

    /** Render all visible skinned chairs whose target block has a BER. */
    public static void renderWorld(RenderLevelStageEvent ev) {
        if (ev.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) return;

        Minecraft mc = Minecraft.getInstance();
        Level level = mc.level;
        if (level == null) return;

        Map<Long, ChairSkinEntry> entries = ChairSkinClientCache.entriesForCurrentDimension();
        if (entries == null || entries.isEmpty()) return;

        Vec3 cam = ev.getCamera().getPosition();
        PoseStack ps = ev.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        boolean drew = false;

        for (Map.Entry<Long, ChairSkinEntry> e : entries.entrySet()) {
            long key = e.getKey();
            BlockPos pos = BlockPos.of(key);

            double dx = pos.getX() + 0.5 - cam.x;
            double dy = pos.getY() + 0.5 - cam.y;
            double dz = pos.getZ() + 0.5 - cam.z;
            if (dx * dx + dy * dy + dz * dz > MAX_DISTANCE_SQ) continue;
            if (!ev.getFrustum().isVisible(new AABB(pos).inflate(2.0))) continue;

            BlockState chairState = level.getBlockState(pos);
            if (!(chairState.getBlock() instanceof ChairBlock)) continue;

            BlockState target = ChairSkinState.resolve(chairState, e.getValue());
            if (target == null) continue;

            BlockEntity be = proxy(level, pos, key, e.getValue(), target);
            if (be == null) continue;

            BlockEntityRenderer<BlockEntity> renderer = mc.getBlockEntityRenderDispatcher().getRenderer(be);
            if (renderer == null) continue;

            ps.pushPose();
            // Same camera-relative translation vanilla LevelRenderer uses for BEs.
            ps.translate(pos.getX() - cam.x, pos.getY() - cam.y, pos.getZ() - cam.z);
            renderer.render(be, ev.getPartialTick(), ps, buffers,
                    LevelRenderer.getLightColor(level, pos), OverlayTexture.NO_OVERLAY);
            ps.popPose();
            drew = true;
        }

        if (drew) buffers.endBatch();
    }

    /** Render the target's BER into the GUI preview using the same pose as renderSingleBlock. */
    public static void renderPreview(Level level, BlockState targetState, PoseStack ps,
                                     MultiBufferSource buffers, int light, int overlay) {
        if (level == null || targetState == null) return;

        BlockEntity be = newBlockEntity(targetState.getBlock(), BlockPos.ZERO, targetState);
        if (be == null) return;
        be.setLevel(level);
        be.setBlockState(targetState);

        BlockEntityRenderer<BlockEntity> renderer =
                Minecraft.getInstance().getBlockEntityRenderDispatcher().getRenderer(be);
        if (renderer == null) return;

        renderer.render(be, 0.0F, ps, buffers, light, overlay);
    }

    private static BlockEntity proxy(Level level, BlockPos pos, long key,
                                     ChairSkinEntry entry, BlockState target) {
        Proxy cached = PROXIES.get(key);
        if (cached != null && cached.entry().equals(entry) && cached.target().equals(target)) {
            cached.be().setLevel(level);
            return cached.be();
        }

        BlockEntity be = newBlockEntity(target.getBlock(), pos, target);
        if (be == null) {
            PROXIES.remove(key);
            return null;
        }

        be.setLevel(level);
        be.setBlockState(target);
        PROXIES.put(key, new Proxy(entry, target, be));
        return be;
    }

    /**
     * Production jars carry SRG method names, dev jars carry MCP names. Try both
     * so a proxy BE can be created for any target block without a hard dependency.
     */
    private static BlockEntity newBlockEntity(net.minecraft.world.level.block.Block block,
                                              BlockPos pos, BlockState state) {
        for (String name : new String[]{"m_142194_", "newBlockEntity"}) {
            try {
                Method m = block.getClass().getMethod(name, BlockPos.class, BlockState.class);
                Object result = m.invoke(block, pos, state);
                if (result instanceof BlockEntity be) return be;
            } catch (ReflectiveOperationException ignored) {
                // Try the other mapping name.
            }
        }
        return null;
    }
}
