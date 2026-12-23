package com.icewolf.otcplus.review;

import cn.breezeth.ordertocook.core.ModConstants;
import cn.breezeth.ordertocook.item.OrderItem;
import cn.breezeth.ordertocook.util.DataCompat;
import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.client.gui.GuiGraphics;
import org.joml.Matrix4f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Client thread only. Waiting bars advance from the level clock without per-tick packets. */
public final class ReviewOverlay {
    private static final class Entry {
        final ReviewFrame frame;
        final long received;
        final Vec3 anchor;
        boolean drawn;
        Entry(ReviewFrame frame, long received, Vec3 anchor) {
            this.frame = frame;
            this.received = received;
            this.anchor = anchor;
        }
    }
    private static final Map<UUID, Entry> entries = new HashMap<>();
    private static boolean visible = true;

    public static void receive(ReviewFrame frame) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || frame.status() < -1 || frame.status() > 5 || !level.dimension().location().toString().equals(frame.dimension())) return;
        // Capture the seated position before OTC dismounts or removes the guest.
        Entry last = entries.get(frame.uuid());
        Vec3 anchor = null;
        if (frame.status() > 0 && last != null && last.frame.status() < 0) anchor = last.anchor;
        if (frame.status() != 0 && anchor == null) {
            Entity npc = level.getEntity(frame.entity());
            anchor = npc != null && npc.getUUID().equals(frame.uuid())
                    ? ReviewSpace.anchor(npc, npc.position().add(ReviewClient.nameOffset(npc, 1)))
                    : new Vec3(frame.x(), frame.y() + 0.5, frame.z());
        }
        entries.put(frame.uuid(), new Entry(frame, level.getGameTime(), anchor));
    }

    private static int activeMenu = -1;
    private static String summary = "";

    static void clear() { entries.clear(); activeMenu = -1; ManualScreen.clear(); }

    public static void summary(int menu, net.minecraft.nbt.CompoundTag data) {
        if (data == null) return;
        ManualScreen.receive(menu, data);
        activeMenu = menu;
        summary = data.getString("text");
    }

    static void summary(cn.breezeth.ordertocook.screen.OrderMachineScreen screen, net.minecraft.client.gui.GuiGraphics g) {
        if (Minecraft.getInstance().screen instanceof ManualScreen || screen.getMenu().containerId != activeMenu) return;
        drawSummary(g, screen.width, Math.max(1, screen.oc$getGuiTop() - 21), summary);
    }

    static void drawSummary(GuiGraphics g, int width, int y, String summary) {
        Font font = Minecraft.getInstance().font;
        int w = font.width(summary);
        float scale = Math.min(1f, (width - 18f) / (w + 14));
        int x = -w / 2;
        g.pose().pushPose();
        g.pose().translate(width / 2, y, 0);
        g.pose().scale(scale, scale, 1);
        g.fill(x - 6, 0, x + w + 6, 16, 0xFF392419);
        g.fill(x - 5, 1, x + w + 5, 15, 0xFFB98746);
        g.fill(x - 4, 2, x + w + 4, 14, 0xFF2F241C);
        g.drawString(font, summary, x, 4, 0xFFFFDA89, false);
        g.pose().popPose();
    }

    static void toggle() {
        visible = !visible;
        var player = Minecraft.getInstance().player;
        if (player != null) player.displayClientMessage(Component.literal(visible ? "已显示顾客满意度" : "已隐藏顾客满意度"), true);
    }

    static void tooltip(ItemStack stack, List<Component> lines) {
        if (!(stack.getItem() instanceof OrderItem)) return;
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        var data = DataCompat.copy(stack);
        if (data == null || data.getBoolean(ModConstants.NBT_DELIVERY)) return;
        long left = data.getLong(ModConstants.NBT_EXPIRY_TICK) - level.getGameTime();
        if (left > 0 && left <= ServiceTime.WARNING)
            lines.add(Component.literal("临期订单 · 接单不会延长时限").withStyle(ChatFormatting.RED));
    }

    static void name(Entity npc, Matrix4f pose, MultiBufferSource buffers, float partial) {
        if (entries.isEmpty() || !visible) return;
        Entry entry = entries.get(npc.getUUID());
        if (entry == null || entry.frame.status() != 0 || entry.frame.entity() != npc.getId()) return;
        // Plot coordinates cannot be compared to a world camera. Draw these once
        // after entities using the interpolated structure pose, even if names are hidden.
        if (ReviewSpace.moving(npc)) return;
        entry.drawn = true;
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.level != npc.level() || mc.options.hideGui || npc.isInvisible()) return;
        long now = mc.level.getGameTime();
        ServiceTime time = entry.frame.time();
        if (now >= time.deadline()) return;
        Vec3 camera = mc.gameRenderer.getMainCamera().getPosition();
        Vec3 position = npc.getPosition(partial);
        double distance = camera.distanceToSqr(position.x, position.y + npc.getBbHeight(), position.z);
        if (distance > 16 * 16) return;

        // Do not skip later render passes: the first one may be a shader shadow pass.
        drawBar(mc, npc, pose, buffers, partial, time, now, distance);
    }

    private static void drawBar(Minecraft mc, Entity npc, Matrix4f pose, MultiBufferSource buffers,
                                float partial, ServiceTime time, long now, double distance) {
        var matrix = ReviewNameplate.transform(pose, ReviewClient.nameOffset(npc, partial),
                mc.getEntityRenderDispatcher().cameraOrientation(), Math.sqrt(distance));
        display(mc, npc, matrix, buffers, time, now);
    }

    private static void display(Minecraft mc, Entity npc, Matrix4f matrix, MultiBufferSource buffers,
                                ServiceTime time, long now) {
        ReviewNameplate.render(matrix, buffers, mc.font, time.percent(now), time.goodThreshold(), time.fiveThreshold(),
                time.deadline() - now,
                mc.crosshairPickEntity == npc);
    }

    // Use the same world render pass as labels, even after the seated entity has gone.
    // The event pose already includes exactly the transforms used for entities on each loader.
    static void afterEntities(Matrix4f pose, Camera camera, float partial) {
        if (entries.isEmpty()) return;
        var mc = Minecraft.getInstance();
        ClientLevel world = mc.level;
        if (world == null) return;
        String dimension = world.dimension().location().toString();
        long now = world.getGameTime();
        boolean show = visible && !mc.options.hideGui && mc.player != null;
        Vec3 eye = camera.getPosition();
        for (var it = entries.values().iterator(); it.hasNext();) {
            Entry entry = it.next();
            ReviewFrame frame = entry.frame;
            long age = now - entry.received;
            int status = frame.status();
            if (!frame.dimension().equals(dimension) || (status > 0 ? age >= 60
                    : status < 0 ? age > 420 : now >= frame.time().deadline())) {
                it.remove();
                continue;
            }
            if (status < 0) continue;
            if (status > 0) {
                if (!show) continue;
                Vec3 anchor = ReviewSpace.world(world, entry.anchor, partial);
                double d2 = eye.distanceToSqr(anchor.x, anchor.y - 0.5, anchor.z);
                if (d2 > 16 * 16) continue;
                var matrix = ReviewNameplate.starTransform(pose, anchor.subtract(eye),
                        mc.getEntityRenderDispatcher().cameraOrientation(), Math.sqrt(d2));
                ReviewNameplate.stars(matrix, mc.renderBuffers().bufferSource(), status, age + partial);
                continue;
            }
            if (entry.drawn) {
                entry.drawn = false;
                continue;
            }
            // A third-party renderer may omit the name event. Reuse the same bar and depth test.
            Entity npc = world.getEntity(frame.entity());
            if (npc == null || !npc.getUUID().equals(frame.uuid())) {
                if (age > 40) it.remove();
                continue;
            }
            if (!show || npc.isInvisible()) continue;
            boolean moving = ReviewSpace.moving(npc);
            Vec3 pos = moving ? npc.position() : npc.getPosition(partial);
            Vec3 label = pos.add(ReviewClient.nameOffset(npc, partial));
            if (moving) label = ReviewSpace.world(world, ReviewSpace.anchor(npc, label), partial);
            double d2 = eye.distanceToSqr(label.x, label.y - 0.5, label.z);
            if (d2 > 16 * 16) continue;
            var matrix = ReviewNameplate.transform(pose, label.subtract(eye),
                    mc.getEntityRenderDispatcher().cameraOrientation(), Math.sqrt(d2));
            display(mc, npc, matrix, mc.renderBuffers().bufferSource(), frame.time(), now);
        }
    }
}
