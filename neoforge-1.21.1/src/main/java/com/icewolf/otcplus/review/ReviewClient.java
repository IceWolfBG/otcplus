package com.icewolf.otcplus.review;

import com.icewolf.otcplus.OtcPlus;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import org.joml.Matrix4f;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;
import net.minecraft.commands.Commands;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

@EventBusSubscriber(modid = OtcPlus.MOD_ID, value = Dist.CLIENT)
public final class ReviewClient {
    static final net.minecraft.resources.ResourceLocation MANUAL =
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(OtcPlus.MOD_ID, "textures/gui/manual.png");

    static Vec3 nameOffset(Entity npc, float partial) {
        var offset = npc.getAttachments().getNullable(net.minecraft.world.entity.EntityAttachment.NAME_TAG,
                0, npc.getViewYRot(partial));
        return offset == null ? new Vec3(0, npc.getBbHeight() + 0.5, 0) : offset.add(0, 0.5, 0);
    }

    // Same local X direction as EntityRenderer.renderNameTag on this version.
    static final float NAME_X = 1f;

    @SubscribeEvent
    public static void name(RenderNameTagEvent event) {
        ReviewOverlay.name(event.getEntity(), event.getPoseStack().last().pose(),
                event.getMultiBufferSource(), event.getPartialTick());
    }

    static void vertex(VertexConsumer v, Matrix4f matrix, float x, float y, int color) {
        v.addVertex(matrix, x, y, 0).setColor(color).setLight(LightTexture.FULL_BRIGHT);
    }

    @SubscribeEvent
    public static void afterEntities(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES)
            ReviewOverlay.afterEntities(event.getPoseStack().last().pose(), event.getCamera(),
                    event.getPartialTick().getGameTimeDeltaPartialTick(false));
    }

    @SubscribeEvent
    public static void init(net.neoforged.neoforge.client.event.ScreenEvent.Init.Post event) {
        if (event.getScreen() instanceof cn.breezeth.ordertocook.screen.OrderMachineScreen screen)
            event.addListener(ManualScreen.button(screen));
    }

    @SubscribeEvent
    public static void screen(net.neoforged.neoforge.client.event.ScreenEvent.Render.Post event) {
        if (event.getScreen() instanceof cn.breezeth.ordertocook.screen.OrderMachineScreen screen)
            ReviewOverlay.summary(screen, event.getGuiGraphics());
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { ReviewOverlay.clear(); }

    @SubscribeEvent
    public static void tooltip(ItemTooltipEvent event) {
        ReviewOverlay.tooltip(event.getItemStack(), event.getToolTip());
    }

    @SubscribeEvent
    public static void register(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("otcplus").then(Commands.literal("bars").executes(context -> {
            ReviewOverlay.toggle();
            return 1;
        })));
    }
}
