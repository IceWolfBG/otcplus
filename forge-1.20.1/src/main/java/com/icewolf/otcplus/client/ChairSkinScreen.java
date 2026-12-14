package com.icewolf.otcplus.client;

import com.icewolf.otcplus.chairskin.ChairCandidates;
import com.icewolf.otcplus.chairskin.ChairSkinEntry;
import com.icewolf.otcplus.chairskin.ChairSkinNetwork;
import com.icewolf.otcplus.chairskin.ChairSkinState;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.model.data.ModelData;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Config GUI for a single OTC chair: pick a look-alike block and rotate it. */
public class ChairSkinScreen extends Screen {
    private static final int LIST_X = 20, LIST_Y = 46, LIST_W = 250, LIST_H = 200;
    private static final int ROW_H = 20;
    private static final int PREVIEW_X = 360, PREVIEW_Y = 60;

    private final BlockPos chairPos;
    private final List<ResourceLocation> all = ChairCandidates.get();
    private final List<ResourceLocation> filtered = new ArrayList<>();

    private EditBox search;
    private int scroll = 0;
    private int selected = -1;
    private ResourceLocation selectedId = null;
    // Default yaw base is 180 so a freshly picked block faces the guest side,
    // matching how OTC chairs seat NPCs (see ChairSkinState.resolve).
    private int yaw = 180;
    private float spin = -30.0F;

    public ChairSkinScreen(BlockPos chairPos) {
        super(Component.translatable("otcplus.chairskin.title"));
        this.chairPos = chairPos;
        this.filtered.addAll(all);
    }

    @Override
    protected void init() {
        int cx = this.width / 2;
        search = new EditBox(this.font, LIST_X, 18, LIST_W, 20, Component.translatable("otcplus.chairskin.search"));
        search.setResponder(this::applyFilter);
        addRenderableWidget(search);

        addRenderableWidget(Button.builder(Component.translatable("otcplus.chairskin.rotate"), b -> {
            yaw = (yaw + 90) % 360;
        }).bounds(PREVIEW_X, 224, 76, 20).build());

        addRenderableWidget(Button.builder(Component.translatable("otcplus.chairskin.apply"), b -> apply())
                .bounds(cx - 60, this.height - 32, 116, 20).build());

        addRenderableWidget(Button.builder(Component.translatable("otcplus.chairskin.clear"), b -> {
            ChairSkinNetwork.sendTo(new ChairSkinNetwork.ClearBindingC2S(chairPos));
            this.onClose();
        }).bounds(cx + 64, this.height - 32, 76, 20).build());

        addRenderableWidget(Button.builder(Component.literal("✕"), b -> this.onClose())
                .bounds(this.width - 30, 12, 20, 20).build());
    }

    private void applyFilter(String query) {
        filtered.clear();
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        for (ResourceLocation id : all) {
            String s = (id.toString() + " " + ChairCandidates.displayName(id)).toLowerCase(Locale.ROOT);
            if (q.isEmpty() || s.contains(q)) filtered.add(id);
        }
        scroll = 0;
        selected = -1;
        selectedId = null;
    }

    private void apply() {
        if (selectedId == null) return;
        ChairSkinNetwork.sendTo(new ChairSkinNetwork.SetBindingC2S(chairPos, selectedId, yaw));
        this.onClose();
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (mouseX >= LIST_X && mouseX <= LIST_X + LIST_W && mouseY >= LIST_Y && mouseY <= LIST_Y + LIST_H) {
            int maxScroll = Math.max(0, filtered.size() - LIST_H / ROW_H);
            scroll = Mth.clamp(scroll - (int) Math.signum(delta), 0, maxScroll);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (mouseX >= LIST_X && mouseX <= LIST_X + LIST_W && mouseY >= LIST_Y && mouseY <= LIST_Y + LIST_H) {
            int row = (int) ((mouseY - LIST_Y) / ROW_H) + scroll;
            if (row >= 0 && row < filtered.size()) {
                selected = row;
                selectedId = filtered.get(row);
                yaw = 180;
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g);
        g.drawCenteredString(this.font, this.title, this.width / 2, 10, 0xFFFFFF);

        // list panel
        g.fill(LIST_X - 2, LIST_Y - 2, LIST_X + LIST_W + 2, LIST_Y + LIST_H + 2, 0x80000000);
        int visibleRows = LIST_H / ROW_H;
        for (int i = 0; i < visibleRows && (scroll + i) < filtered.size(); i++) {
            int idx = scroll + i;
            ResourceLocation id = filtered.get(idx);
            int y = LIST_Y + i * ROW_H;
            boolean isSel = (idx == selected);
            g.fill(LIST_X, y, LIST_X + LIST_W, y + ROW_H,
                    isSel ? 0xFF3A6EA5 : (idx % 2 == 0 ? 0x20FFFFFF : 0x10FFFFFF));
            String label = ChairCandidates.displayName(id) + "  §7" + id.toString();
            g.drawString(this.font, label, LIST_X + 4, y + 5, isSel ? 0xFFFFFF : 0xDDDDDD, false);
        }

        // preview panel
        g.fill(PREVIEW_X - 10, PREVIEW_Y - 10, PREVIEW_X + 110, PREVIEW_Y + 150, 0x80000000);
        g.drawCenteredString(this.font, Component.translatable("otcplus.chairskin.preview"),
                PREVIEW_X + 50, PREVIEW_Y - 4, 0xFFFFFF);
        if (selectedId != null) {
            renderPreview(g, selectedId, yaw, PREVIEW_X + 50, PREVIEW_Y + 60);
        }
        g.drawCenteredString(this.font, "yaw " + yaw + "°", PREVIEW_X + 50, PREVIEW_Y + 132, 0xAAAAAA);

        super.render(g, mouseX, mouseY, partialTick);
    }

    private void renderPreview(GuiGraphics g, ResourceLocation id, int yawDeg, int x, int y) {
        // Resolve through the SAME code path used for the real in-world render so the
        // preview always matches the final result. Use the real chair state at chairPos
        // when available; fall back to a synthetic north-facing chair otherwise.
        BlockState chairState = null;
        if (Minecraft.getInstance().level != null) {
            chairState = Minecraft.getInstance().level.getBlockState(chairPos);
        }
        BlockState previewState = null;
        if (chairState != null) {
            previewState = ChairSkinState.resolve(chairState, new ChairSkinEntry(id, yawDeg));
        }
        if (previewState == null) {
            Block block = BuiltInRegistries.BLOCK.get(id);
            previewState = block.defaultBlockState();
        }

        PoseStack ps = g.pose();
        ps.pushPose();
        ps.translate(x, y, 100);

        // GUI rendering runs with depth testing OFF (see GameRenderer). Without depth,
        // every face of the block overwrites the previous one in submit order, which
        // looks like an x-ray / see-through mess. Turn depth testing on for the 3D
        // preview and restore it afterwards so normal GUI widgets stay unaffected.
        // Mirroring Y below also flips triangle winding, so disable back-face culling
        // for the duration of the preview.
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        RenderSystem.disableCull();

        // Mirror only Y: GUI's Y axis points down while a block's +Y is up, so a Y
        // mirror stands the model upright. Crucially it leaves +Z untouched, so the
        // model's FRONT still faces the viewer. Rotating 180 about X (the old code)
        // flipped +Z too, which showed the block's back and reversed its facing.
        // This scale(1,-1,1) form is exactly what vanilla item rendering uses.
        ps.scale(48.0F, -48.0F, 48.0F);
        // Small downward tilt so the top face is visible (isometric feel).
        ps.mulPose(com.mojang.math.Axis.XP.rotationDegrees(20.0F));
        ps.mulPose(com.mojang.math.Axis.YP.rotationDegrees(spin));
        // renderSingleBlock draws from (0,0,0)..(1,1,1); shift so it spins around its center.
        ps.translate(-0.5F, -0.5F, -0.5F);

        BlockRenderDispatcher dispatcher = Minecraft.getInstance().getBlockRenderer();
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        dispatcher.renderSingleBlock(previewState, ps, buffers, LightTexture.FULL_BRIGHT,
                OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
        // Furniture such as tavern bar stools keeps its seat/back in a BER, not
        // in the block model; render that too so the preview matches in-world.
        ChairSkinBerSupport.renderPreview(Minecraft.getInstance().level, previewState, ps,
                buffers, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        buffers.endBatch();

        // Restore GUI render state.
        RenderSystem.enableCull();
        RenderSystem.disableDepthTest();
        ps.popPose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
