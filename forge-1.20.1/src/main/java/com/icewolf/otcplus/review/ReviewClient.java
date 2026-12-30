package com.icewolf.otcplus.review;

import com.icewolf.otcplus.OtcPlus;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import org.joml.Matrix4f;
import net.minecraftforge.client.event.RenderNameTagEvent;
import net.minecraft.commands.Commands;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;

@Mod.EventBusSubscriber(modid = OtcPlus.MOD_ID, value = Dist.CLIENT)
public final class ReviewClient {
    static final net.minecraft.resources.ResourceLocation MANUAL =
            new net.minecraft.resources.ResourceLocation(OtcPlus.MOD_ID, "textures/gui/manual.png");

    static Vec3 nameOffset(Entity npc, float partial) {
        return new Vec3(0, npc.getNameTagOffsetY(), 0);
    }

    // Same local X direction as EntityRenderer.renderNameTag on this version.
    static final float NAME_X = -1f;

    @SubscribeEvent
    public static void name(RenderNameTagEvent event) {
        ReviewOverlay.name(event.getEntity(), event.getPoseStack().last().pose(),
                event.getMultiBufferSource(), event.getPartialTick());
    }

    static void vertex(VertexConsumer v, Matrix4f matrix, float x, float y, int color) {
        vertex(v, matrix, x, y, 0f, color);
    }

    static void vertex(VertexConsumer v, Matrix4f matrix, float x, float y, float z, int color) {
        v.vertex(matrix, x, y, z).color(color).uv2(LightTexture.FULL_BRIGHT).endVertex();
    }

    @SubscribeEvent
    public static void afterEntities(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES)
            ReviewOverlay.afterEntities(event.getPoseStack().last().pose(), event.getCamera(),
                    event.getPartialTick());
    }

    @SubscribeEvent
    public static void init(net.minecraftforge.client.event.ScreenEvent.Init.Post event) {
        if (event.getScreen() instanceof cn.breezeth.ordertocook.screen.OrderMachineScreen screen)
            event.addListener(ManualScreen.button(screen));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void screen(net.minecraftforge.client.event.ScreenEvent.Render.Post event) {
        if (event.getScreen() instanceof cn.breezeth.ordertocook.screen.OrderMachineScreen screen)
            ReviewOverlay.summary(screen, event.getGuiGraphics(), (int)event.getMouseX(), (int)event.getMouseY());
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

    /** Mod-bus events cannot ride on the game-bus subscriber above, so they get their own class. */
    @Mod.EventBusSubscriber(modid = OtcPlus.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class Overlays {
        @SubscribeEvent
        public static void register(net.minecraftforge.client.event.RegisterGuiOverlaysEvent event) {
            // HUD pass for the goggles inspect panel; the world labels use RenderLevelStageEvent.
            event.registerAboveAll("atmosphere_goggles",
                    (gui, graphics, partialTick, width, height) -> AtmosphereGlassesOverlay.renderHud(graphics, partialTick));
        }
    }
}
