package com.astrix;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

public final class Draw {
    public static final int WHITE = 0xFFF4F2FF;
    public static final int MUTED = 0xFFA5A1C0;
    private static final Style FONT = Style.EMPTY.withFont(Identifier.of("astrix", "ui"));

    private static TextRenderer renderer() {
        return MinecraftClient.getInstance().textRenderer;
    }

    public static int width(String s) {
        return renderer().getWidth(Text.literal(s).setStyle(FONT));
    }

    public static void text(DrawContext c, String s, int x, int y, int color) {
        c.drawText(renderer(), Text.literal(s).setStyle(FONT), x, y, color, false);
    }

    /** Rounded rectangle drawn in real screen pixels with smoothed corners. */
    public static void round(DrawContext c, float x, float y, float w, float h, float radius, int color) {
        double s = MinecraftClient.getInstance().getWindow().getScaleFactor();
        int px = (int) Math.round(x * s);
        int py = (int) Math.round(y * s);
        int pw = (int) Math.round(w * s);
        int ph = (int) Math.round(h * s);
        int r = Math.min((int) Math.round(radius * s), Math.min(pw, ph) / 2);

        c.getMatrices().push();
        c.getMatrices().scale((float) (1 / s), (float) (1 / s), 1f);
        c.fill(px, py + r, px + pw, py + ph - r, color);
        for (int i = 0; i < r; i++) {
            double dy = r - i - 0.5;
            double inset = r - Math.sqrt(r * r - dy * dy);
            int full = (int) Math.ceil(inset);
            int alpha = (int) ((color >>> 24) * (full - inset));
            int edge = (alpha << 24) | (color & 0xFFFFFF);
            for (int row : new int[]{py + i, py + ph - i - 1}) {
                c.fill(px + full, row, px + pw - full, row + 1, color);
                if (full > 0 && alpha > 3) {
                    c.fill(px + full - 1, row, px + full, row + 1, edge);
                    c.fill(px + pw - full, row, px + pw - full + 1, row + 1, edge);
                }
            }
        }
        c.getMatrices().pop();
    }
}
