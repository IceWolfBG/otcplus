package com.icewolf.otcplus.review;

import com.icewolf.otcplus.item.OtcPlusItems;
import com.icewolf.otcplus.seat.SeatClientCache;
import cn.breezeth.ordertocook.block.ChairBlock;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Client-only atmosphere inspection while the goggles are worn.
 *
 * <p>Only two kinds of seats are ever scored: chairs the player explicitly registered with the
 * seat marker (the ones mirrored in {@link SeatClientCache}) and native Order To Cook chairs
 * ({@link ChairBlock}).  Other "chair-looking" blocks from decoration mods are ignored until
 * the player registers them, so a room full of decorative chairs costs nothing.
 *
 * <p>Unfocused seats carry a compact world label with the five-score average only.  The seat the
 * crosshair rests on is described by a screen-space panel modelled after Create's goggle overlay:
 * a tooltip box next to the crosshair with the goggles icon floating over its top-left corner,
 * fading and sliding in over a short moment.
 *
 * <p>Scanning is spread over ticks instead of re-running for every seat at once: newly found
 * seats enter a rotation queue that recomputes a couple of seats per tick, and the native chair
 * sweep advances a budget of columns per tick, so a hall full of chairs no longer causes a
 * periodic spike on the render thread.
 */
final class AtmosphereGlassesOverlay {
    private static final class Cached {
        final long tick;
        final AtmospherePreview.Values values;
        final boolean nativeChair;
        /** Section-cache signature the values were computed from; Long.MIN_VALUE while pending. */
        final long revision;
        /** Global section revision when the values were computed; -1 while pending. */
        final int globalRevision;
        /** Chunk columns loaded in the window at computation time. */
        final int chunkMask;
        final int average;
        final String label;
        final float labelWidth;

        private Cached(long tick, AtmospherePreview.Values values, boolean nativeChair, long revision,
                       int globalRevision, int chunkMask, int average, String label, float labelWidth) {
            this.tick = tick;
            this.values = values;
            this.nativeChair = nativeChair;
            this.revision = revision;
            this.globalRevision = globalRevision;
            this.chunkMask = chunkMask;
            this.average = average;
            this.label = label;
            this.labelWidth = labelWidth;
        }

        static Cached pending(boolean nativeChair) {
            return new Cached(Long.MIN_VALUE, null, nativeChair, Long.MIN_VALUE, -1, 0, 0, null, 0f);
        }

        static Cached of(long tick, AtmospherePreview.Values values, boolean nativeChair, long revision,
                         int globalRevision, int chunkMask) {
            int average = Math.round((values.comfort() + values.beauty() + values.warmth()
                    + values.entertainment() + values.luxury()) / 5f);
            String label = "氛围 " + average;
            float width = Minecraft.getInstance().font.width(label);
            return new Cached(tick, values, nativeChair, revision, globalRevision, chunkMask,
                    average, label, width);
        }

        Cached touched(long tick, int globalRevision, int chunkMask) {
            return new Cached(tick, values, nativeChair, revision, globalRevision, chunkMask,
                    average, label, labelWidth);
        }
    }

    private static final class Drawable {
        long packed;
        BlockPos seat;
        Vec3 anchor;
        double distance;
        Cached cached;

        Drawable set(long packed, BlockPos seat, Vec3 anchor, double distance, Cached cached) {
            this.packed = packed;
            this.seat = seat;
            this.anchor = anchor;
            this.distance = distance;
            this.cached = cached;
            return this;
        }
    }

    private record Panel(List<List<Seg>> rows, int textWidth, int panelHeight) {}

    private record Seg(String text, int color) {}

    /** Focused seat and freshly focused seats refresh at this interval. */
    private static final int REFRESH_TICKS = 20;
    /** How often the registered-seat mirror is polled for additions and removals. */
    private static final int DISCOVERY_TICKS = 20;
    private static final int FOCUS_GRACE_TICKS = 4;
    private static final int RANGE = 18;
    private static final double RANGE_SQR = (double) RANGE * RANGE;
    private static final double KEEP_SQR = (double) (RANGE + 6) * (RANGE + 6);

    /** Seats recomputed per tick from the rotation queue. */
    private static final int REFRESH_PER_TICK = 2;
    /** Columns of the native chair sweep examined per tick (a full circle is about 1013 columns). */
    private static final int SWEEP_COLUMNS_PER_TICK = 32;
    /** Upper bound on per-tick scan work, so a dense furniture cluster cannot spike a frame. */
    private static final long SCAN_BUDGET_NANOS = 1_000_000L;
    /** The chair sweep restarts after this many ticks, or once the player moved far enough. */
    private static final int SWEEP_TICKS = 40;
    private static final double SWEEP_MOVE_SQR = 16.0;

    /** World size of one label pixel. Every layer shares it so the label never breathes. */
    private static final float LABEL_SCALE = 0.014f;

    // HUD panel, following Create's Engineer's Goggles overlay constants.
    private static final int FADE_TICKS = 12;
    private static final int PANEL_OFFSET_X = 20;
    private static final int PANEL_OFFSET_Y = 0;
    private static final int PANEL_BACKGROUND = 0xF0100010;
    private static final int PANEL_BORDER_TOP = 0x505000FF;
    private static final int PANEL_BORDER_BOTTOM = 0x5028007F;
    private static final int COLOR_TITLE = 0xFFFFFFFF;
    private static final int COLOR_LABEL = 0xFFAAAAAA;
    private static final int COLOR_EFFECT = 0xFFFFFFFF;
    private static final int COLOR_AVERAGE = 0xFFFFDA89;
    private static final int COLOR_COMFORT = 0xFFB9E6FF;
    private static final int COLOR_BEAUTY = 0xFFFFC5D5;
    private static final int COLOR_WARMTH = 0xFFFFD58A;
    private static final int COLOR_ENTERTAINMENT = 0xFFB8F0CF;
    private static final int COLOR_LUXURY = 0xFFE5C1FF;

    private static final Predicate<BlockState> CHAIR = state -> state.getBlock() instanceof ChairBlock;

    // Client main thread only (world pass and HUD pass).
    private static final Map<Long, Cached> CACHE = new HashMap<>();
    private static final ArrayDeque<Long> ROTATION = new ArrayDeque<>();
    private static final ArrayDeque<Long> SWEEP_COLUMNS = new ArrayDeque<>();
    private static final List<Drawable> VISIBLE = new ArrayList<>();
    private static AtmospherePreview.Values panelValues;
    private static Panel panel;
    private static ItemStack panelIcon;
    private static String dimension = "";
    private static long lastTick = Long.MIN_VALUE;
    private static long lastRegisteredPoll = Long.MIN_VALUE;
    private static boolean sweepActive;
    private static long lastSweepStart = Long.MIN_VALUE;
    private static BlockPos sweepOrigin;
    private static long focusSeat = Long.MIN_VALUE;
    private static long focusStartTick = Long.MIN_VALUE;
    private static long focusResolvedTick = Long.MIN_VALUE;

    private AtmosphereGlassesOverlay() {}

    // ------------------------------------------------------------------ world labels

    static void render(Matrix4f pose, Camera camera, float partial) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel world = mc.level;
        if (world == null || mc.player == null || mc.options.hideGui || !wearingGoggles(mc.player)) {
            VISIBLE.clear();
            resetFocus();
            return;
        }
        if (switchDimension(world)) resetFocus();

        long now = world.getGameTime();
        tickUpdate(world, now);

        Vec3 eye = camera.getPosition();
        long focused = resolveFocus(mc, now);

        int count = 0;
        for (Map.Entry<Long, Cached> entry : CACHE.entrySet()) {
            Cached cached = entry.getValue();
            if (cached.values == null) continue;
            BlockPos seat = BlockPos.of(entry.getKey());
            // Seat positions are plot-space on a Sable structure; render and range-test the
            // projected world position. Ordinary seats are returned unchanged.
            Vec3 anchor = ReviewSpace.world(world, seat.getCenter().add(0, 1.55, 0), partial);
            double distance = eye.distanceToSqr(anchor);
            if (distance > RANGE_SQR) continue;
            if (count == VISIBLE.size()) VISIBLE.add(new Drawable());
            VISIBLE.get(count++).set(entry.getKey(), seat, anchor, distance, cached);
        }
        if (count != VISIBLE.size()) VISIBLE.subList(count, VISIBLE.size()).clear();
        if (count == 0) return;

        // Farther labels first, so a nearer label stays on top when two overlap on screen.
        VISIBLE.sort((a, b) -> Double.compare(b.distance, a.distance));

        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        boolean drew = false;
        for (Drawable label : VISIBLE) {
            // The aimed seat is described by the goggles panel instead of a world label.
            if (label.packed == focused) continue;
            double distance = Math.sqrt(label.distance);
            Matrix4f matrix = ReviewNameplate.transform(pose, label.anchor.subtract(eye),
                    mc.getEntityRenderDispatcher().cameraOrientation(), distance);
            matrix.translate(0, -10f, 0)
                    .scale(LABEL_SCALE / ReviewNameplate.scale(distance));
            mc.font.drawInBatch(label.cached.label, -label.cached.labelWidth / 2f, 0, 0xFFFFE7B0, false,
                    matrix, buffers, Font.DisplayMode.NORMAL, 0xAA241711, LightTexture.FULL_BRIGHT);
            drew = true;
        }
        if (drew) buffers.endBatch(RenderType.textBackground());
    }

    // ------------------------------------------------------------------ Create-style inspect panel

    /** Called from the loader's HUD layer hook once per frame, after the world pass. */
    static void renderHud(GuiGraphics graphics, float partial) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel world = mc.level;
        if (world == null || mc.player == null || mc.options.hideGui || mc.screen != null
                || !wearingGoggles(mc.player)) return;
        if (!world.dimension().location().toString().equals(dimension)) return;

        long now = world.getGameTime();
        long packed = resolveFocus(mc, now);
        if (packed == Long.MIN_VALUE) return;
        Cached cached = CACHE.get(packed);
        if (cached == null || cached.values == null) return;

        float fade = Mth.clamp((now - focusStartTick + partial) / FADE_TICKS, 0f, 1f);
        drawInspectPanel(graphics, mc.font, cached.values, fade);
    }

    private static Panel panelFor(AtmospherePreview.Values v) {
        if (panel == null || !v.equals(panelValues)) {
            List<List<Seg>> rows = new ArrayList<>(7);
            rows.add(List.of(new Seg("氛围护目镜", COLOR_TITLE)));
            rows.add(statRow("舒适 ", v.comfort(), COLOR_COMFORT, "耐心 ", "+" + v.patience() + "%"));
            rows.add(statRow("美观 ", v.beauty(), COLOR_BEAUTY, "心情 ", "+" + v.mood()));
            rows.add(statRow("温馨 ", v.warmth(), COLOR_WARMTH, "小费 ", "+" + v.tipAmount() + "%"));
            rows.add(statRow("娱乐 ", v.entertainment(), COLOR_ENTERTAINMENT, "衰减 ", "-" + v.decayReduction() + "%"));
            rows.add(statRow("豪华 ", v.luxury(), COLOR_LUXURY, "餐费 ", "+" + v.meal() + "%"));
            int average = Math.round((v.comfort() + v.beauty() + v.warmth() + v.entertainment() + v.luxury()) / 5f);
            rows.add(List.of(new Seg("综合氛围 ", COLOR_LABEL), new Seg(Integer.toString(average), COLOR_AVERAGE)));
            rows.add(List.of(new Seg("300 氛围值满客流", COLOR_LABEL)));

            int textWidth = 0;
            for (List<Seg> row : rows) textWidth = Math.max(textWidth, rowWidth(Minecraft.getInstance().font, row));
            int panelHeight = 8;
            if (rows.size() > 1) panelHeight += 2 + (rows.size() - 1) * 10;
            panelValues = v;
            panel = new Panel(rows, textWidth, panelHeight);
        }
        return panel;
    }

    private static ItemStack panelIcon() {
        var item = OtcPlusItems.ATMOSPHERE_GOGGLES.get();
        if (panelIcon == null || !panelIcon.is(item)) panelIcon = new ItemStack(item);
        return panelIcon;
    }

    private static void drawInspectPanel(GuiGraphics g, Font font, AtmospherePreview.Values v, float fade) {
        Panel cachedPanel = panelFor(v);
        List<List<Seg>> rows = cachedPanel.rows();
        int textWidth = cachedPanel.textWidth();
        int panelHeight = cachedPanel.panelHeight();

        int screenWidth = g.guiWidth();
        int screenHeight = g.guiHeight();
        int x = screenWidth / 2 + PANEL_OFFSET_X;
        int y = screenHeight / 2 + PANEL_OFFSET_Y;
        x = Math.min(x, screenWidth - textWidth - 20);
        y = Math.min(y, screenHeight - panelHeight - 20);

        g.pose().pushPose();
        if (fade < 1f) {
            // Same entrance as Create: slide in while fading up.
            g.pose().translate((float) Math.pow(1f - fade, 3) * 8f, 0f, 0f);
        }
        int left = x - 4;
        int top = y - 4;
        int right = x + textWidth + 4;
        int bottom = y + panelHeight + 4;
        drawVerticalGradient(g, left, top, right, bottom,
                withAlpha(PANEL_BORDER_TOP, fade), withAlpha(PANEL_BORDER_BOTTOM, fade));
        g.fill(left + 1, top + 1, right - 1, bottom - 1, withAlpha(PANEL_BACKGROUND, fade));

        int lineY = y;
        for (int i = 0; i < rows.size(); i++) {
            if (i == 1) lineY += 2;
            int lineX = x;
            for (Seg seg : rows.get(i)) {
                g.drawString(font, seg.text(), lineX, lineY, withAlpha(seg.color(), fade), false);
                lineX += font.width(seg.text());
            }
            lineY += 10;
        }

        // Icon floats over the panel's top-left corner, like Create's goggles icon.
        g.renderItem(panelIcon(), x + 10, y - 16);
        g.pose().popPose();
    }

    private static List<Seg> statRow(String label, int score, int scoreColor, String effectLabel, String effect) {
        return List.of(new Seg(label, COLOR_LABEL), new Seg(Integer.toString(score), scoreColor),
                new Seg("   " + effectLabel, COLOR_LABEL), new Seg(effect, COLOR_EFFECT));
    }

    private static int rowWidth(Font font, List<Seg> row) {
        int width = 0;
        for (Seg seg : row) width += font.width(seg.text());
        return width;
    }

    private static void drawVerticalGradient(GuiGraphics g, int x0, int y0, int x1, int y1, int top, int bottom) {
        int height = y1 - y0;
        for (int i = 0; i < height; i++) {
            float t = height <= 1 ? 0f : i / (float) (height - 1);
            g.fill(x0, y0 + i, x1, y0 + i + 1, lerpColor(top, bottom, t));
        }
    }

    private static int lerpColor(int from, int to, float t) {
        int a = Math.round(((from >>> 24) & 0xFF) + ((((to >>> 24) & 0xFF)) - ((from >>> 24) & 0xFF)) * t);
        int r = Math.round(((from >> 16) & 0xFF) + (((to >> 16) & 0xFF) - ((from >> 16) & 0xFF)) * t);
        int g = Math.round(((from >> 8) & 0xFF) + (((to >> 8) & 0xFF) - ((from >> 8) & 0xFF)) * t);
        int b = Math.round((from & 0xFF) + ((to & 0xFF) - (from & 0xFF)) * t);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private static int withAlpha(int color, float fade) {
        int alpha = Math.round(((color >>> 24) & 0xFF) * Mth.clamp(fade, 0f, 1f));
        return (color & 0xFFFFFF) | (alpha << 24);
    }

    // ------------------------------------------------------------------ focus tracking

    private static void resetFocus() {
        focusSeat = Long.MIN_VALUE;
        focusStartTick = Long.MIN_VALUE;
        focusResolvedTick = Long.MIN_VALUE;
    }

    /** Drops all cached seats when leaving a world or reloading the server connection. */
    static void clear() {
        CACHE.clear();
        ROTATION.clear();
        SWEEP_COLUMNS.clear();
        VISIBLE.clear();
        dimension = "";
        lastTick = Long.MIN_VALUE;
        lastRegisteredPoll = Long.MIN_VALUE;
        sweepActive = false;
        lastSweepStart = Long.MIN_VALUE;
        sweepOrigin = null;
        resetFocus();
    }

    private static boolean switchDimension(ClientLevel world) {
        String currentDimension = world.dimension().location().toString();
        if (currentDimension.equals(dimension)) return false;
        dimension = currentDimension;
        CACHE.clear();
        ROTATION.clear();
        SWEEP_COLUMNS.clear();
        sweepActive = false;
        sweepOrigin = null;
        lastSweepStart = Long.MIN_VALUE;
        lastTick = Long.MIN_VALUE;
        lastRegisteredPoll = Long.MIN_VALUE;
        resetFocus();
        return true;
    }

    /**
     * Keeps the panel on the last seat for a few ticks after the crosshair slips off it
     * (cracks between blocks, a passing mob, a one-frame EntityHitResult).  Resolved once per
     * game tick so the world pass and the HUD pass always agree on the inspected seat.
     */
    private static long resolveFocus(Minecraft mc, long now) {
        if (focusResolvedTick == now) return focusSeat;
        focusResolvedTick = now;
        if (mc.hitResult instanceof BlockHitResult hit) {
            BlockPos hitPos = hit.getBlockPos();
            long packed = hitPos.asLong();
            Cached cached = CACHE.get(packed);
            if (cached == null || cached.values == null) {
                ClientLevel world = mc.level;
                if (world != null) {
                    boolean registered = SeatClientCache.entries(dimension).containsKey(packed);
                    boolean nativeChair = world.getBlockState(hitPos).getBlock() instanceof ChairBlock;
                    // Looking at a Sable seat from outside the normal scan radius should still
                    // work: the ray already gives us its plot-space block position.
                    if (registered || nativeChair) {
                        Cached fresh = scan(world, packed, nativeChair, now);
                        if (fresh != null && fresh.values != null) {
                            cached = fresh;
                            CACHE.put(packed, fresh);
                        }
                    }
                }
            }
            if (cached != null && cached.values != null) {
                if (packed != focusSeat) {
                    focusSeat = packed;
                    focusStartTick = now;
                    refreshFocused(mc, packed, now);
                } else if (now - cached.tick >= REFRESH_TICKS) {
                    refreshFocused(mc, packed, now);
                }
                return focusSeat;
            }
        }
        if (focusSeat != Long.MIN_VALUE && now - focusStartTick <= FOCUS_GRACE_TICKS) return focusSeat;
        focusSeat = Long.MIN_VALUE;
        focusStartTick = Long.MIN_VALUE;
        return Long.MIN_VALUE;
    }

    private static void refreshFocused(Minecraft mc, long packed, long now) {
        ClientLevel world = mc.level;
        if (world == null) return;
        Cached current = CACHE.get(packed);
        if (current == null) return;
        BlockPos seat = BlockPos.of(packed);
        if (!world.hasChunkAt(seat)) return;
        // Unchanged global revision and loaded chunk columns mean nothing was invalidated since the
        // last scan. Only otherwise do we pay for the exact per-window signature.
        int globalRevision = DecorCacheRevisions.current();
        int chunkMask = AtmospherePreview.chunkMask(world, seat);
        if (current.values != null) {
            if ((current.globalRevision == globalRevision && current.chunkMask == chunkMask)
                    || AtmospherePreview.revision(world, seat) == current.revision) {
                // Still exact: only reset the refresh timer so an idle crosshair does not re-hash
                // the section signature on every refresh tick.
                CACHE.put(packed, current.touched(now, globalRevision, chunkMask));
                return;
            }
        }
        Cached fresh = scan(world, packed, current.nativeChair, now);
        if (fresh == null) CACHE.remove(packed);
        else CACHE.put(packed, fresh);
    }

    private static boolean wearingGoggles(Player player) {
        return GogglesWorn.wearing(player);
    }

    // ------------------------------------------------------------------ seat cache

    private static boolean inRange(long packed, Vec3 center, double radiusSqr) {
        double dx = BlockPos.getX(packed) + 0.5 - center.x;
        double dy = BlockPos.getY(packed) + 0.5 - center.y;
        double dz = BlockPos.getZ(packed) + 0.5 - center.z;
        return dx * dx + dy * dy + dz * dz <= radiusSqr;
    }

    /**
     * Per-tick budget: work spread evenly across ticks so hundreds of chairs or dozens of
     * registered seats never produce a single-frame spike.
     */
    private static void tickUpdate(ClientLevel world, long now) {
        if (now == lastTick) return;
        lastTick = now;
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null) return;
        Vec3 center = ReviewSpace.center(player);
        BlockPos origin = BlockPos.containing(center);

        if (!CACHE.isEmpty()) {
            CACHE.entrySet().removeIf(e -> e.getKey() != focusSeat && !inRange(e.getKey(), center, KEEP_SQR));
        }
        long deadline = System.nanoTime() + SCAN_BUDGET_NANOS;
        pollRegisteredSeats(world, center, now);
        refreshNext(world, center, now, deadline);
        sweepChairs(world, origin, center, now, deadline);
    }

    private static void pollRegisteredSeats(ClientLevel world, Vec3 center, long now) {
        if (lastRegisteredPoll != Long.MIN_VALUE && now - lastRegisteredPoll < DISCOVERY_TICKS) return;
        lastRegisteredPoll = now;
        Map<Long, Integer> registered = SeatClientCache.entries(dimension);
        CACHE.entrySet().removeIf(e -> !e.getValue().nativeChair && !registered.containsKey(e.getKey()));
        for (Long packed : registered.keySet()) {
            if (CACHE.containsKey(packed)) continue;
            if (!inRange(packed, center, RANGE_SQR)) continue;
            if (!world.hasChunkAt(BlockPos.of(packed))) continue;
            // Queued pending; the rotation computes it within a few ticks.
            CACHE.put(packed, Cached.pending(false));
            ROTATION.addLast(packed);
        }
    }

    private static void refreshNext(ClientLevel world, Vec3 center, long now, long deadline) {
        int budget = REFRESH_PER_TICK;
        boolean worked = false;
        while (budget-- > 0 && !ROTATION.isEmpty()) {
            if (worked && System.nanoTime() >= deadline) break;
            worked = true;
            long key = ROTATION.pollFirst();
            Cached current = CACHE.get(key);
            if (current == null) continue;
            ROTATION.addLast(key);
            if (!inRange(key, center, RANGE_SQR)) continue;
            BlockPos seat = BlockPos.of(key);
            if (!world.hasChunkAt(seat)) continue;
            int globalRevision = DecorCacheRevisions.current();
            int chunkMask = AtmospherePreview.chunkMask(world, seat);
            if (current.values != null) {
                if (current.globalRevision == globalRevision && current.chunkMask == chunkMask) continue;
                if (AtmospherePreview.revision(world, seat) == current.revision) {
                    CACHE.put(key, current.touched(now, globalRevision, chunkMask));
                    continue;
                }
            }
            Cached fresh = scan(world, key, current.nativeChair, now);
            if (fresh == null) CACHE.remove(key);
            else CACHE.put(key, fresh);
        }
    }

    private static Cached scan(ClientLevel world, long packed, boolean nativeChair, long now) {
        BlockPos seat = BlockPos.of(packed);
        boolean stillChair = world.getBlockState(seat).getBlock() instanceof ChairBlock;
        if (nativeChair && !stillChair) {
            if (!SeatClientCache.entries(dimension).containsKey(packed)) return null;
            nativeChair = false;
        }
        AtmospherePreview.Values values = AtmospherePreview.scan(world, seat);
        // Signature is taken after the scan so newly built section caches are already included.
        long revision = AtmospherePreview.revision(world, seat);
        return Cached.of(now, values, nativeChair, revision, DecorCacheRevisions.current(),
                AtmospherePreview.chunkMask(world, seat));
    }

    private static void sweepChairs(ClientLevel world, BlockPos origin, Vec3 center, long now, long deadline) {
        if (!sweepActive) {
            boolean recent = lastSweepStart != Long.MIN_VALUE
                    && now - lastSweepStart < SWEEP_TICKS
                    && sweepOrigin != null
                    && sweepOrigin.distSqr(origin) <= SWEEP_MOVE_SQR;
            if (recent) return;
            lastSweepStart = now;
            sweepOrigin = origin.immutable();
            sweepActive = true;
            SWEEP_COLUMNS.clear();
            int ox = origin.getX(), oz = origin.getZ();
            for (int dx = -RANGE; dx <= RANGE; dx++) {
                for (int dz = -RANGE; dz <= RANGE; dz++) {
                    if (dx * dx + dz * dz > RANGE_SQR) continue;
                    SWEEP_COLUMNS.addLast(BlockPos.asLong(ox + dx, 0, oz + dz));
                }
            }
        }
        int budget = SWEEP_COLUMNS_PER_TICK;
        boolean worked = false;
        while (budget-- > 0 && !SWEEP_COLUMNS.isEmpty()) {
            if (worked && System.nanoTime() >= deadline) break;
            worked = true;
            sweepColumn(world, SWEEP_COLUMNS.pollFirst(), origin.getY(), center);
        }
        if (SWEEP_COLUMNS.isEmpty()) sweepActive = false;
    }

    private static void sweepColumn(ClientLevel world, long column, int centerY, Vec3 center) {
        int x = BlockPos.getX(column), z = BlockPos.getZ(column);
        int chunkX = x >> 4, chunkZ = z >> 4;
        if (!world.hasChunk(chunkX, chunkZ)) return;
        LevelChunk chunk = (LevelChunk) world.getChunk(chunkX, chunkZ);
        LevelChunkSection[] sections = chunk.getSections();
        int localX = x & 15, localZ = z & 15;
        LevelChunkSection section = null;
        int lastIndex = Integer.MIN_VALUE;
        boolean usable = false;
        for (int y = centerY - 4; y <= centerY + 6; y++) {
            int index = chunk.getSectionIndex(y);
            if (index != lastIndex) {
                lastIndex = index;
                section = index >= 0 && index < sections.length ? sections[index] : null;
                usable = section != null && !section.hasOnlyAir() && section.maybeHas(CHAIR);
            }
            if (!usable) continue;
            BlockState state = section.getBlockState(localX, y & 15, localZ);
            if (!(state.getBlock() instanceof ChairBlock)) continue;
            long key = BlockPos.asLong(x, y, z);
            if (CACHE.containsKey(key)) continue;
            if (!inRange(key, center, RANGE_SQR)) continue;
            CACHE.put(key, Cached.pending(true));
            ROTATION.addLast(key);
        }
    }
}