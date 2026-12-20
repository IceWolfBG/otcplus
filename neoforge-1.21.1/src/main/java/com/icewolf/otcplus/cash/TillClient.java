package com.icewolf.otcplus.cash;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;


@EventBusSubscriber(modid=CashRegister.MOD_ID,bus=EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class TillClient {
    private static final ModelResourceLocation DRAWER = ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(CashRegister.MOD_ID,"block/drawer"));
    @SubscribeEvent public static void setup(RegisterMenuScreensEvent e) {
        e.register(CashRegister.MENU.get(),TillScreen::new);
    }
    @SubscribeEvent public static void load(ModelEvent.RegisterAdditional e) { e.register(DRAWER); }
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e) {
        e.registerBlockEntityRenderer(CashRegister.TILL.get(),ctx -> new Drawer());
    }
    private static final class Drawer implements BlockEntityRenderer<Till> {
        @Override public void render(Till till,float partial,PoseStack pose,MultiBufferSource buffers,int light,int overlay) {
            var mc = Minecraft.getInstance();
            Direction d = till.getBlockState().getValue(TillBlock.FACE);
            pose.pushPose();
            pose.translate(.5,0,.5);
            pose.mulPose(Axis.YP.rotationDegrees(180-d.toYRot()));
            if (till.display > 0) {
                pose.pushPose();
                pose.translate(-4.9/16,11.99/16,1.97/16);
                String amount = Long.toString(till.display);
                int width = mc.font.width(amount);
                float scale = Math.min(.013f,.61f/width);
                pose.scale(-scale,-scale,scale);
                mc.font.drawInBatch(amount,-width,0,0xffffdf99,false,pose.last().pose(),buffers,
                        net.minecraft.client.gui.Font.DisplayMode.NORMAL,0,light);
                pose.popPose();
            }
            pose.translate(-.5,0,-.5-.375*till.slide(partial));
            mc.getBlockRenderer().getModelRenderer().renderModel(pose.last(),buffers.getBuffer(RenderType.solid()),
                till.getBlockState(),mc.getModelManager().getModel(DRAWER),1,1,1,light,overlay);
            pose.popPose();
        }
    }
}
