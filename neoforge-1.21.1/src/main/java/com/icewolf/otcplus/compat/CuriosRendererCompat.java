package com.icewolf.otcplus.compat;

import com.icewolf.otcplus.item.OtcPlusItems;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.client.CuriosRendererRegistry;
import top.theillusivec4.curios.api.client.ICurioRenderer;

/** Optional Curios client renderer for the goggles while they are placed in the head curio slot. */
public final class CuriosRendererCompat {
    private static final ModelLayerLocation LAYER = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath("otcplus", "atmosphere_goggles"), "curios");

    private CuriosRendererCompat() {}

    public static void init(IEventBus modBus) {
        modBus.addListener(CuriosRendererCompat::registerLayer);
        modBus.addListener(CuriosRendererCompat::registerRenderer);
    }

    private static void registerLayer(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(LAYER, () -> LayerDefinition.create(mesh(), 1, 1));
    }

    private static void registerRenderer(FMLClientSetupEvent event) {
        event.enqueueWork(() -> CuriosRendererRegistry.register(
                OtcPlusItems.ATMOSPHERE_GOGGLES.get(),
                () -> new Renderer(Minecraft.getInstance().getEntityModels().bakeLayer(LAYER))));
    }

    private static MeshDefinition mesh() {
        MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0);
        mesh.getRoot().addOrReplaceChild("head", CubeListBuilder.create(), PartPose.ZERO);
        return mesh;
    }

    private static final class Renderer implements ICurioRenderer {
        private final HumanoidModel<LivingEntity> model;

        private Renderer(ModelPart part) {
            this.model = new HumanoidModel<>(part);
        }

        @Override
        public <T extends LivingEntity, M extends EntityModel<T>> void render(
                ItemStack stack, SlotContext slotContext, PoseStack pose, RenderLayerParent<T, M> parent,
                MultiBufferSource buffers, int light, float limbSwing, float limbSwingAmount,
                float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
            LivingEntity entity = slotContext.entity();
            model.setupAnim(entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
            model.prepareMobModel(entity, limbSwing, limbSwingAmount, partialTick);
            ICurioRenderer.followHeadRotations(entity, model.head);

            pose.pushPose();
            pose.translate(model.head.x / 16.0, model.head.y / 16.0, model.head.z / 16.0);
            pose.mulPose(Axis.ZP.rotation(model.head.zRot));
            pose.mulPose(Axis.YP.rotation(model.head.yRot));
            pose.mulPose(Axis.XP.rotation(model.head.xRot));
            pose.translate(0f, -0.25f, 0f);
            pose.mulPose(Axis.YP.rotationDegrees(180.0f));
            pose.scale(0.625f, -0.625f, -0.625f);

            Minecraft.getInstance().getItemRenderer().renderStatic(
                    stack, ItemDisplayContext.HEAD, light, OverlayTexture.NO_OVERLAY,
                    pose, buffers, Minecraft.getInstance().level, 0);
            pose.popPose();
        }
    }
}