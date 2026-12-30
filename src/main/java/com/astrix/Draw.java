package com.astrix;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

public final class Draw {
    public static final int WHITE = 0xFFF4F2FF;
    public static final int MUTED = 0xFFA5A1C0;
    /** Extra scale and origin of the panel being drawn, in GUI units. */
    private static float k = 1f;
    private static float originX, originY;
    /** Rounding of the panel being drawn, or -1 for the client wide setting. */
    private static float panelRounding = -1f;

    public static void rounding(float value) {
        panelRounding = value;
    }

    public static float rounding() {
        return panelRounding >= 0 ? panelRounding : Config.num("round", 0.5f);
    }

    private static double guiScale() {
        return MinecraftClient.getInstance().getWindow().getScaleFactor();
    }

    public static void begin(DrawContext c, int x, int y, float scale) {
        originX = x;
        originY = y;
        k = scale;
        c.getMatrices().push();
        c.getMatrices().translate((float) x, (float) y, 0f);
        c.getMatrices().scale(scale, scale, 1f);
    }

    public static void end(DrawContext c) {
        c.getMatrices().pop();
        originX = 0;
        originY = 0;
        k = 1f;
        panelRounding = -1f;
        alpha = 1f;
        Config.use(null);
    }

    /** Fade of the panel being drawn. */
    public static float alpha = 1f;

    private static int faded(int color) {
        return alpha >= 1f ? color : ((int) ((color >>> 24) * Math.max(0, alpha)) << 24) | (color & 0xFFFFFF);
    }

    public static int width(String s) {
        return Fonts.width(Lang.t(s), (float) (guiScale() * k));
    }

    public static void text(DrawContext c, String s, int x, int y, int color) {
        s = Lang.t(s);
        float scale = (float) (guiScale() * k);
        // Dark text sits on accent buttons and gets no glow
        if (Config.flag("glow") && (color & 0xFFFFFF) != 0x100C24) {
            int strength = (int) ((60 + Features.value("glow", 0) * 190) * ((color >>> 24) / 255f));
            Fonts.draw(c, s, x, y, scale, faded(strength << 24 | (Config.accent() & 0xFFFFFF)), true);
        }
        Fonts.draw(c, s, x, y, scale, faded(color), false);
    }

    public static String fit(String s, int max) {
        s = Lang.t(s);
        if (width(s) <= max) return s;
        while (s.length() > 1 && width(s + "…") > max) s = s.substring(0, s.length() - 1);
        return s + "…";
    }

    /** Blurs whatever is already on screen under a rounded area (coordinates of the current panel). */
    public static void blur(DrawContext c, float x, float y, float w, float h, float radius, float strength) {
        if (strength < 0.05f || Config.flag("optimize")) return;
        double s = guiScale();
        c.draw();
        Blur.apply((int) Math.round((originX + x * k) * s), (int) Math.round((originY + y * k) * s),
                (int) Math.round(w * k * s), (int) Math.round(h * k * s),
                (int) Math.round(radius(w, h, radius) * k * s), 1 + Math.round(strength * 4));
    }

    /** Rounded rectangle drawn in real screen pixels with smoothed corners. */
    public static void round(DrawContext c, float x, float y, float w, float h, float radius, int color) {
        raw(c, x, y, w, h, radius(w, h, radius), color);
    }

    /** Smooth rectangle fading from the top colour to the bottom one, in real screen pixels. */
    public static void gradient(DrawContext c, float x, float y, float w, float h, int top, int bottom) {
        double s = guiScale() * k;
        c.getMatrices().push();
        c.getMatrices().scale((float) (1 / s), (float) (1 / s), 1f);
        c.fillGradient((int) Math.round(x * s), (int) Math.round(y * s), (int) Math.round((x + w) * s),
                (int) Math.round((y + h) * s), top, bottom);
        c.getMatrices().pop();
    }

    /** Applies the user's rounding setting; dots and pills keep their shape. */
    public static float radius(float w, float h, float radius) {
        float half = Math.min(w, h) / 2f;
        if (radius < 4 || radius >= half - 0.5f) return radius;
        return Math.min(half, radius * rounding() * 2f);
    }

    /** Antialiased circle outline, computed per real screen pixel. */
    public static void ring(DrawContext c, float cx, float cy, float radius, float thickness, int color) {
        double s = guiScale();
        double x = Math.round(cx * s), y = Math.round(cy * s), r = radius * s, half = thickness * s / 2;
        int reach = (int) Math.ceil(r + half + 1);
        c.getMatrices().push();
        c.getMatrices().scale((float) (1 / s), (float) (1 / s), 1f);
        for (int dy = -reach; dy < reach; dy++) {
            for (int dx = -reach; dx < reach; dx++) {
                double cover = Math.min(1, half + 0.5 - Math.abs(Math.hypot(dx + 0.5, dy + 0.5) - r));
                if (cover <= 0.02) continue;
                int alpha = (int) ((color >>> 24) * cover);
                c.fill((int) x + dx, (int) y + dy, (int) x + dx + 1, (int) y + dy + 1, alpha << 24 | (color & 0xFFFFFF));
            }
        }
        c.getMatrices().pop();
    }

    /** Shadow fading out on all four sides. */
    public static void shadow(DrawContext c, float w, float h, float radius, float strength, float spread) {
        if (strength < 0.02f) return;
        int layers = Config.flag("optimize") ? 4 : 14;
        float corner = radius(w, h, radius);
        for (int i = layers; i >= 1; i--) {
            float d = 1f + spread * i / layers;
            int alpha = Math.max(1, (int) (strength * 255 * 1.3f / layers * (1.35f - i / (float) layers)));
            raw(c, -d, -d, w + d * 2, h + d * 2, corner + d, alpha << 24);
        }
    }

    private static void raw(DrawContext c, float x, float y, float w, float h, float radius, int color) {
        color = faded(color);
        double s = guiScale() * k;
        int px = (int) Math.round(x * s);
        int py = (int) Math.round(y * s);
        int pw = (int) Math.round(w * s);
        int ph = (int) Math.round(h * s);
        int r = Math.max(0, Math.min((int) Math.round(radius * s), Math.min(pw, ph) / 2));

        c.getMatrices().push();
        c.getMatrices().scale((float) (1 / s), (float) (1 / s), 1f);
        c.fill(px, py + r, px + pw, py + ph - r, color);
        // Every corner pixel gets the exact share of the circle that covers it
        for (int i = 0; i < r; i++) {
            double dy = r - i - 0.5;
            int from = (int) Math.max(0, Math.floor(r - Math.sqrt(Math.max(0, (r + 0.5) * (r + 0.5) - dy * dy))) - 1);
            int full = Math.min(r, (int) Math.ceil(r - Math.sqrt(Math.max(0, (r - 0.5) * (r - 0.5) - dy * dy))) + 1);
            for (int row : new int[]{py + i, py + ph - i - 1}) {
                c.fill(px + full, row, px + pw - full, row + 1, color);
                for (int j = from; j < full; j++) {
                    double cover = Math.max(0, Math.min(1, r - Math.hypot(r - j - 0.5, dy) + 0.5));
                    int alpha = (int) ((color >>> 24) * cover);
                    if (alpha < 2) continue;
                    int edge = (alpha << 24) | (color & 0xFFFFFF);
                    c.fill(px + j, row, px + j + 1, row + 1, edge);
                    c.fill(px + pw - j - 1, row, px + pw - j, row + 1, edge);
                }
            }
        }
        c.getMatrices().pop();
    }
}
