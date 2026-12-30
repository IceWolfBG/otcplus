package com.icewolf.otcplus.review;

import cn.breezeth.ordertocook.core.ModConstants;
import cn.breezeth.ordertocook.item.OrderItem;
import cn.breezeth.ordertocook.util.DataCompat;
import com.icewolf.otcplus.item.OtcPlusItems;
import com.icewolf.otcplus.seat.SeatClientCache;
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
    private static int starTrafficPercent = 100;
    private static int starQualityPercent = 0;
    private static int decorTrafficPercent = 0;
    private static int totalTrafficPercent = 100;

    static void clear() {
        entries.clear();
        activeMenu = -1;
        summary = "";
        starTrafficPercent = 100;
        starQualityPercent = 0;
        decorTrafficPercent = 0;
        totalTrafficPercent = 100;
        SeatClientCache.clearAll();
        AtmosphereGlassesOverlay.clear();
        ManualScreen.clear();
    }

    public static void summary(int menu, net.minecraft.nbt.CompoundTag data) {
        if (data == null) return;
        ManualScreen.receive(menu, data);
        activeMenu = menu;
        summary = data.getString("text");
        starTrafficPercent = data.contains("starTrafficPct") ? data.getInt("starTrafficPct") : 100;
        starQualityPercent = data.contains("starQualityPct") ? data.getInt("starQualityPct") : 0;
        decorTrafficPercent = data.contains("decorTrafficPct") ? data.getInt("decorTrafficPct") : 0;
        totalTrafficPercent = data.contains("trafficPct") ? data.getInt("trafficPct") : starTrafficPercent;
    }

    static void summary(cn.breezeth.ordertocook.screen.OrderMachineScreen screen,
                        net.minecraft.client.gui.GuiGraphics g, int mouseX, int mouseY) {
        if (Minecraft.getInstance().screen instanceof ManualScreen || screen.getMenu().containerId != activeMenu) return;
        int[] avoid = {ManualScreen.buttonX(screen), ManualScreen.buttonY(screen),
                ManualScreen.BUTTON_WIDTH, ManualScreen.BUTTON_HEIGHT};
        int[] gui = {screen.oc$getGuiLeft(), screen.oc$getGuiTop(),
                screen.oc$getBackgroundWidth(), screen.oc$getBackgroundHeight()};
        drawSummary(g, screen.width, Math.max(1, screen.oc$getGuiTop() - 21), summary, mouseX, mouseY, avoid, gui);
    }

    static void drawSummary(GuiGraphics g, int width, int y, String summary, int mouseX, int mouseY) {
        drawSummary(g, width, y, summary, mouseX, mouseY, null, null);
    }

    private static void drawSummary(GuiGraphics g, int width, int y, String summary, int mouseX, int mouseY,
                                    int[] avoid, int[] gui) {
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

        int separator = summary.indexOf('·');
        String rating = separator < 0 ? summary : summary.substring(0, separator).trim();
        int ratingWidth = Math.max(1, Math.round((font.width(rating) + 8) * scale));
        int left = width / 2 + Math.round((x - 6) * scale);
        if (mouseX >= left && mouseX <= left + ratingWidth && mouseY >= y && mouseY <= y + Math.round(16 * scale)) {
            // Fixed above the star rating portion instead of following the mouse; the screen
            // overload also passes the GUI rectangle as a fallback when the top is too tight.
            int anchorY = y + Math.round(16 * scale) + 4;
            drawStarTooltip(g, font, left + ratingWidth / 2, anchorY, y, avoid, gui);
        }
    }

    static void drawSummary(GuiGraphics g, int width, int y, String summary) {
        drawSummary(g, width, y, summary, -1, -1, null, null);
    }

    private static boolean overlaps(int x, int y, int w, int h, int[] r) {
        return x < r[0] + r[2] && x + w > r[0] && y < r[1] + r[3] && y + h > r[1];
    }

    private static void drawStarTooltip(GuiGraphics g, Font font, int anchorX, int anchorY, int barTop,
                                        int[] avoid, int[] gui) {
        String traffic = "星级客流  " + signed(starTrafficPercent - 100) + "%";
        String tips = "小费机会  " + signed(starQualityPercent) + "%";
        String decor = "氛围客流  " + signed(decorTrafficPercent) + "%";
        String total = "合计客流  " + totalTrafficPercent + "%";
        String[] lines = {"餐厅星级与氛围", traffic, decor, total, tips, "三星为标准状态"};
        int width = 0;
        for (String line : lines) width = Math.max(width, font.width(line));
        width += 10;
        int height = lines.length * 11 + 8;
        int screenW = Minecraft.getInstance().getWindow().getGuiScaledWidth();
        int screenH = Minecraft.getInstance().getWindow().getGuiScaledHeight();
        // Preferred: directly above the star rating, in the empty area over the top bar.
        // This never covers the order slots, the left button column or the right-side JEI panel.
        int x = Math.max(4, Math.min(anchorX - width / 2, screenW - width - 4));
        int y = barTop - height - 4;
        if (y < 4) {
            // With a large GUI scale there is no room above the summary bar. Draw the panel
            // directly over the order area instead of squeezing it under the whole machine UI.
            y = anchorY;
            if (avoid != null && overlaps(x, y, width, height, avoid)) {
                int right = avoid[0] + avoid[2] + 4;
                int left = avoid[0] - width - 4;
                int below = avoid[1] + avoid[3] + 4;
                int above = avoid[1] - height - 4;
                if (right + width <= screenW - 4) x = right;
                else if (left >= 4) x = left;
                else if (below + height <= screenH - 4) y = below;
                else if (above >= 4) y = above;
            }
        }
        x = Math.max(4, Math.min(x, screenW - width - 4));
        y = Math.max(4, Math.min(y, screenH - height - 4));
        // Order slots are rendered as batched items; flush them first so this hover panel is
        // always painted on top of the order icons instead of underneath them.
        g.flush();
        g.fill(x, y, x + width, y + height, 0xFF392419);
        g.fill(x + 1, y + 1, x + width - 1, y + height - 1, 0xFFB98746);
        g.fill(x + 3, y + 3, x + width - 3, y + height - 3, 0xFF2F241C);
        for (int i = 0; i < lines.length; i++) {
            int color = i == 0 ? 0xFFFFDA89 : i == 1 ? signedColor(starTrafficPercent - 100)
                    : i == 2 ? signedColor(decorTrafficPercent)
                    : i == 3 ? 0xFFE8D6B5
                    : i == 4 ? signedColor(starQualityPercent) : 0xFFE8D6B5;
            g.drawString(font, lines[i], x + 5, y + 5 + i * 11, color, false);
        }
    }

    private static String signed(int value) {
        return value > 0 ? "+" + value : Integer.toString(value);
    }

    private static int signedColor(int value) {
        return value > 0 ? 0xFF73E6A0 : value < 0 ? 0xFFFF8A7A : 0xFFE8D6B5;
    }

    static void toggle() {
        visible = !visible;
        var player = Minecraft.getInstance().player;
        if (player != null) player.displayClientMessage(Component.literal(visible ? "已显示顾客满意度" : "已隐藏顾客满意度"), true);
    }

    static void tooltip(ItemStack stack, List<Component> lines) {
        if (stack.is(OtcPlusItems.ATMOSPHERE_GOGGLES.get())) {
            if (!net.minecraft.client.gui.screens.Screen.hasShiftDown()) {
                lines.add(Component.translatable("item.otcplus.atmosphere_goggles.tip.hold").withStyle(ChatFormatting.GRAY));
            } else {
                lines.add(Component.translatable("item.otcplus.atmosphere_goggles.tip.use").withStyle(ChatFormatting.GRAY));
                lines.add(Component.translatable("item.otcplus.atmosphere_goggles.tip.inspect").withStyle(ChatFormatting.GRAY));
                lines.add(Component.translatable("item.otcplus.atmosphere_goggles.tip.traffic").withStyle(ChatFormatting.GRAY));
            }
            return;
        }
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
        var mc = Minecraft.getInstance();
        ClientLevel world = mc.level;
        if (world == null) return;
        if (entries.isEmpty()) {
            AtmosphereGlassesOverlay.render(pose, camera, partial);
            return;
        }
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
        AtmosphereGlassesOverlay.render(pose, camera, partial);
    }
}
