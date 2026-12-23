package com.icewolf.otcplus.review;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Quaternionfc;

/** Use the entity's interpolated nameplate transform for the entire waiting display. */
final class ReviewNameplate {
    private ReviewNameplate() {}

    static float scale(double distance) { return (float)Math.max(0.008, Math.min(0.025, distance * 0.0045)); }

    static Matrix4f transform(Matrix4fc entity, Vec3 offset, Quaternionfc facing, double distance) {
        // Keep the size close to the HUD version at counter distance. Never round the
        // anchor to scaled GUI coordinates or interpolate it from a previous frame.
        float scale = scale(distance);
        return new Matrix4f(entity).translate((float)offset.x, (float)offset.y, (float)offset.z)
                .rotate(facing).scale(ReviewClient.NAME_X * scale, -scale, scale);
    }

    // Compile each row into runs once. Draw adjacent faces instead of overlapping layers.
    private record Run(int x, int y, int width, int rgb) {}

    private static Run[] sprite(int[] palette, String... rows) {
        var runs = new java.util.ArrayList<Run>();
        for (int y = 0; y < rows.length; y++) {
            String row = rows[y];
            for (int start = 0, end; start < row.length(); start = end) {
                char c = row.charAt(start);
                end = start + 1;
                while (end < row.length() && row.charAt(end) == c) end++;
                if (c != '.') runs.add(new Run(start, y, end - start, palette[c-'0']));
            }
        }
        return runs.toArray(Run[]::new);
    }

    private static final String[] SHAPE = {
        "....0....", "...010...", "...020...", "000121000", "012222230",
        ".0022330.", "..02330..", ".0230330.", ".030.030.", ".00...00."
    };
    private static final Run[] GOLD = sprite(new int[]{0x492415,0xFFF5B1,0xFFCF43,0xE38722}, SHAPE);
    private static final Run[] EMPTY = sprite(new int[]{0x321F1B,0xA58059,0x745644,0x604232}, SHAPE);
    private static final Run[] GLASS = sprite(new int[]{0x3B2017,0xF4AB47,0xFFF2AD,0x9C4828},
        "0111110","0022200",".01210.",".00100.","..010..",".00300.",".01210.","0022200","0111110");

    private static void stamp(Matrix4f m, VertexConsumer v, Run[] runs, float x, float y, int alpha) {
        for (Run r : runs)
            rect(m, v, x+r.x, y+r.y, x+r.x+r.width, y+r.y+1, alpha << 24 | r.rgb);
    }

    // Translate to the bar centre in label units, then use a fixed world size for the glyphs.
    static Matrix4f starTransform(Matrix4fc pose, Vec3 relativeName, Quaternionfc facing, double distance) {
        return transform(pose, relativeName, facing, distance).translate(0, -6.5f, 0)
                .scale(0.014f / scale(distance));
    }

    static int starAlpha(float age) {
        return Math.round(255 * Math.min(1, Math.max(0, (60-age)/15)));
    }

    static void stars(Matrix4f matrix, MultiBufferSource buffers, int score, float age) {
        int alpha = starAlpha(age);
        if (alpha == 0) return;
        VertexConsumer v = buffers.getBuffer(RenderType.textBackground());
        for (int i = 0; i < 5; i++)
            stamp(matrix, v, i < score ? GOLD : EMPTY, -26.5f + i*11, -5, alpha);
    }

    private static int blend(int a, int b, double t) {
        int amount = Math.max(0, Math.min(256, (int)(t*256)));
        int rb = ((a & 0xFF00FF)*(256-amount) + (b & 0xFF00FF)*amount) >>> 8;
        int g = ((a & 0xFF00)*(256-amount) + (b & 0xFF00)*amount) >>> 8;
        return 0xFF000000 | (rb & 0xFF00FF) | (g & 0xFF00);
    }

    static int color(double mood, int good, int excellent) {
        if (mood >= excellent) return 0xFF60D991;
        if (mood >= good) return blend(0xFFBADD60,0xFF60D991,(mood-good)/(excellent-good));
        if (mood >= 35) return blend(0xFFFFC951,0xFFBADD60,(mood-35)/(good-35));
        if (mood >= 20) return blend(0xFFFF8A43,0xFFFFC951,(mood-20)/15);
        return blend(0xFFEF524B,0xFFFF8A43,mood/20);
    }

    static float mark(double percent) { return -22 + 44 * (float)(percent / 100); }

    static String detail(long left, boolean focus, double mood) {
        long sec = (left + 19) / 20;
        return (focus ? (int)mood + "%  " : "") + sec / 60 + ":" + (sec % 60 < 10 ? "0" : "") + sec % 60;
    }

    static void render(Matrix4f matrix, MultiBufferSource buffers, Font font, double mood, int good, int excellent, long left, boolean focus) {
        VertexConsumer v = buffers.getBuffer(RenderType.textBackground());
        boolean warning = left <= ServiceTime.WARNING;
        int rim = warning ? blend(0xFF632D22,0xFFBD5234,0.5 + 0.5*Math.cos(left*Math.PI/20)) : 0xFF40251B;
        int brass = 0xFFE9AE52;
        float four = mark(good), five = mark(excellent);
        rect(matrix, v, -24, -9, four-0.5f, -8, rim);
        rect(matrix, v, four-0.5f, -9, four+0.5f, -8, 0xFFFFE5AA);
        rect(matrix, v, four+0.5f, -9, five-0.5f, -8, rim);
        rect(matrix, v, five-0.5f, -9, five+0.5f, -8, 0xFFFFD154);
        rect(matrix, v, five+0.5f, -9, 24, -8, rim);
        rect(matrix, v, four-1, -10, four+1, -9, 0xFFF4D69C);
        rect(matrix, v, five-1, -10, five+1, -9, 0xFFFFCA48);
        rect(matrix, v, -24, -5, 24, -4, rim);
        for (int side = 0; side < 2; side++) {
            int x = side == 0 ? -25 : 22;
            rect(matrix, v, x, -8, x+1, -5, rim);
            rect(matrix, v, x+2, -8, x+3, -5, rim);
            rect(matrix, v, x+1, -8, x+2, -7, 0xFFFFE79D);
            rect(matrix, v, x+1, -7, x+2, -5, brass);
        }
        float end = mark(mood);
        int fill = color(mood, good, excellent);
        if (end > -22) {
            rect(matrix, v, -22, -8, end, -7, blend(fill,0xFFFFFF,0.33));
            rect(matrix, v, -22, -7, end, -6, fill);
            rect(matrix, v, -22, -6, end, -5, blend(fill,0xFF321B12,0.22));
        }
        if (end < 22) rect(matrix, v, end, -8, 22, -5, 0xFF664535);
        if (focus || warning) {
            String line = detail(left, focus, mood);
            float x = -font.width(line)/2f + (warning ? 5 : 0);
            if (warning) stamp(matrix, v, GLASS, x-10, -22, 255);
            font.drawInBatch(line, x, -22, warning ? 0xFFFF957C : 0xFFFFECCA,
                    false, matrix, buffers, Font.DisplayMode.NORMAL, 0xCD261915, LightTexture.FULL_BRIGHT);
        }
    }

    private static void rect(Matrix4f matrix, VertexConsumer v, float l, float top, float r, float bottom, int color) {
        ReviewClient.vertex(v, matrix, l, bottom, color);
        ReviewClient.vertex(v, matrix, r, bottom, color);
        ReviewClient.vertex(v, matrix, r, top, color);
        ReviewClient.vertex(v, matrix, l, top, color);
    }
}
