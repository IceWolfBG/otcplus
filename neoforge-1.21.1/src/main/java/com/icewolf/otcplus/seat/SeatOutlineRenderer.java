package com.icewolf.otcplus.seat;

import com.icewolf.otcplus.OtcPlus;
import com.icewolf.otcplus.item.OtcPlusItems;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.util.Map;

/**
 * Draws a thick green outline around every registered seat while the player holds a Seat Tag.
 *
 * <p>Outline geometry follows the selection outline used by the restaurant automation project:
 * twelve thin boxes make up the frame, drawn with a solid entity render type and full-bright so
 * the outline stays readable in the dark. Seats on a Sable structure get the structure's own
 * render pose, so the frame rotates and scales with the ship instead of sitting axis-aligned in
 * world space.
 */
@EventBusSubscriber(modid = OtcPlus.MOD_ID, bus = EventBusSubscriber.Bus.GAME, value = Dist.CLIENT)
public final class SeatOutlineRenderer {
    /** Plain white texture: the outline only needs colour. */
    private static final ResourceLocation WHITE = ResourceLocation.withDefaultNamespace("textures/misc/white.png");
    private static final float THICKNESS = 0.075F;
    private static final float[] COLOR = {0.25F, 0.95F, 0.45F, 1.0F};
    private static final float[] ARROW_COLOR = {1.0F, 0.80F, 0.16F, 1.0F};
    private static final double RANGE_SQR = 32.0D * 32.0D;

    private SeatOutlineRenderer() {}

    @SubscribeEvent
    public static void onRenderStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;

        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || mc.level == null) return;
        if (!holdingMarker(player)) return;

        String dimKey = SeatData.dimKey(mc.level);
        Map<Long, Integer> entries = SeatClientCache.entries(dimKey);
        if (entries.isEmpty()) return;

        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Vec3 cameraPos = event.getCamera().getPosition();
        Vec3 cameraOffset = cameraPos.reverse();
        Vec3 look = new Vec3(event.getCamera().getLookVector());
        Vec3 playerPos = player.position();
        PoseStack poseStack = event.getPoseStack();
        VertexConsumer consumer = mc.renderBuffers().bufferSource().getBuffer(RenderType.entitySolid(WHITE));

        for (Map.Entry<Long, Integer> entry : entries.entrySet()) {
            long posLong = entry.getKey();
            int facing = entry.getValue();
            BlockPos pos = BlockPos.of(posLong);
            SeatRenderPose pose = SableSeats.renderPose(mc.level, pos, partialTick);
            // Project moving seats before range testing. Ignore distant ordinary blocks without a chunk lookup.
            if (pose == null) {
                if (pos.distToCenterSqr(playerPos) > RANGE_SQR || !mc.level.hasChunkAt(pos)
                        || mc.level.getBlockState(pos).isAir()) continue;
            } else if (pose.center().distanceToSqr(playerPos) > RANGE_SQR) continue;
            Vec3 seatCenter = pose != null ? pose.center()
                    : new Vec3(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D);
            if (behindCamera(cameraPos, look, seatCenter)) continue;

            poseStack.pushPose();
            if (pose != null) {
                Vec3 center = pose.center();
                poseStack.translate(center.x + cameraOffset.x, center.y + cameraOffset.y, center.z + cameraOffset.z);
                poseStack.mulPose(pose.rotation());
                poseStack.scale(pose.sx(), pose.sy(), pose.sz());
                renderThickAABB(poseStack, consumer, new AABB(-0.5D, -0.5D, -0.5D, 0.5D, 0.5D, 0.5D), THICKNESS, COLOR);

                // The Sable pose is centred on the block; move to its bottom centre for the arrow.
                poseStack.pushPose();
                poseStack.translate(0.0D, -0.5D, 0.0D);
                renderArrow(poseStack, consumer, facing);
                poseStack.popPose();
            } else {
                poseStack.translate(cameraOffset.x, cameraOffset.y, cameraOffset.z);
                renderThickAABB(poseStack, consumer, new AABB(pos).inflate(0.002D), THICKNESS, COLOR);
            }
            poseStack.popPose();

            if (pose == null) {
                // Flat arrow floating one block above the seat block, pointing where the customer will face.
                // A fixed block-local height keeps every seat's arrow level even when chair models differ.
                poseStack.pushPose();
                poseStack.translate(cameraOffset.x + pos.getX() + 0.5D,
                        cameraOffset.y + pos.getY(), cameraOffset.z + pos.getZ() + 0.5D);
                renderArrow(poseStack, consumer, facing);
                poseStack.popPose();
            }
        }
    }

    /** Arrow in the seat's local space: origin at the block's bottom centre, forward is +Z. */
    private static void renderArrow(PoseStack poseStack, VertexConsumer consumer, int facing) {
        poseStack.pushPose();
        poseStack.translate(0.0D, 1.02D, 0.0D);
        // Local +Z maps to EAST (+X) at +90 deg, so negative facing*90 gives S/W/N/E for 0..3.
        poseStack.mulPose(Axis.YP.rotationDegrees(-(facing & 3) * 90.0F));

        float top = 0.06F;
        // Shaft runs from slightly behind the seat centre toward the front edge.
        solidBox(poseStack, consumer, -0.045D, 0.0D, -0.17D, 0.045D, top, 0.23D, ARROW_COLOR);

        // Two angled wings form the arrowhead pointing along +Z.
        poseStack.pushPose();
        poseStack.translate(-0.0725D, 0.0D, 0.30D);
        poseStack.mulPose(Axis.YP.rotationDegrees(36.0F));
        solidBox(poseStack, consumer, -0.045D, 0.0D, -0.13D, 0.045D, top, 0.13D, ARROW_COLOR);
        poseStack.popPose();

        poseStack.pushPose();
        poseStack.translate(0.0725D, 0.0D, 0.30D);
        poseStack.mulPose(Axis.YP.rotationDegrees(-36.0F));
        solidBox(poseStack, consumer, -0.045D, 0.0D, -0.13D, 0.045D, top, 0.13D, ARROW_COLOR);
        poseStack.popPose();

        poseStack.popPose();
    }

    private static boolean behindCamera(Vec3 eye, Vec3 look, Vec3 target) {
        double dx = target.x - eye.x, dy = target.y - eye.y, dz = target.z - eye.z;
        double distSqr = dx * dx + dy * dy + dz * dz;
        if (distSqr <= 1.0E-6D) return false;
        return dx * look.x + dy * look.y + dz * look.z < -0.15D * Math.sqrt(distSqr);
    }

    private static boolean holdingMarker(Player player) {
        var marker = OtcPlusItems.SEAT_MARKER.get();
        return player.getMainHandItem().is(marker) || player.getOffhandItem().is(marker);
    }

    /** Twelve edges, each a thin box, forming a thick frame that reads at any angle. */
    private static void renderThickAABB(PoseStack poseStack, VertexConsumer consumer,
                                        AABB box, float thickness, float[] color) {
        float t = thickness / 2.0F;
        double minX = box.minX, minY = box.minY, minZ = box.minZ;
        double maxX = box.maxX, maxY = box.maxY, maxZ = box.maxZ;

        for (int i = 0; i < 2; i++) {
            double y = i == 0 ? minY : maxY;
            for (int j = 0; j < 2; j++) {
                double z = j == 0 ? minZ : maxZ;
                solidBox(poseStack, consumer, minX - t, y - t, z - t, maxX + t, y + t, z + t, color);
            }
        }
        for (int i = 0; i < 2; i++) {
            double x = i == 0 ? minX : maxX;
            for (int j = 0; j < 2; j++) {
                double z = j == 0 ? minZ : maxZ;
                solidBox(poseStack, consumer, x - t, minY - t, z - t, x + t, maxY + t, z + t, color);
            }
        }
        for (int i = 0; i < 2; i++) {
            double x = i == 0 ? minX : maxX;
            for (int j = 0; j < 2; j++) {
                double y = j == 0 ? minY : maxY;
                solidBox(poseStack, consumer, x - t, y - t, minZ - t, x + t, y + t, maxZ + t, color);
            }
        }
    }

    private static void solidBox(PoseStack poseStack, VertexConsumer consumer,
                                 double x0, double y0, double z0,
                                 double x1, double y1, double z1, float[] color) {
        PoseStack.Pose pose = poseStack.last();
        quad(pose, consumer, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, 0, -1, 0, color);
        quad(pose, consumer, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, 0, 1, 0, color);
        quad(pose, consumer, x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0, 0, 0, -1, color);
        quad(pose, consumer, x1, y0, z1, x1, y1, z1, x0, y1, z1, x0, y0, z1, 0, 0, 1, color);
        quad(pose, consumer, x0, y0, z1, x0, y1, z1, x0, y1, z0, x0, y0, z0, -1, 0, 0, color);
        quad(pose, consumer, x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1, 1, 0, 0, color);
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer consumer,
                             double x0, double y0, double z0,
                             double x1, double y1, double z1,
                             double x2, double y2, double z2,
                             double x3, double y3, double z3,
                             float nx, float ny, float nz, float[] color) {
        vertex(pose, consumer, x0, y0, z0, 0, 0, nx, ny, nz, color);
        vertex(pose, consumer, x1, y1, z1, 0, 1, nx, ny, nz, color);
        vertex(pose, consumer, x2, y2, z2, 1, 1, nx, ny, nz, color);
        vertex(pose, consumer, x3, y3, z3, 1, 0, nx, ny, nz, color);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer consumer,
                               double x, double y, double z, float u, float v,
                               float nx, float ny, float nz, float[] color) {
        consumer.addVertex(pose, (float) x, (float) y, (float) z)
                .setColor(color[0], color[1], color[2], color[3])
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT)
                .setNormal(pose, nx, ny, nz);
    }
}
