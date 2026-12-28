package com.astrix;

import net.minecraft.client.gui.DrawContext;

public final class Draw {
    public static final int BG = 0xE60E0D1A;
    public static final int WHITE = 0xFFF4F2FF;
    public static final int MUTED = 0xFFA5A1C0;

    public static void round(DrawContext c, int x, int y, int w, int h, int r, int color) {
        c.fill(x, y + r, x + w, y + h - r, color);
        for (int i = 0; i < r; i++) {
            double dy = r - i - 0.5;
            int inset = r - (int) Math.round(Math.sqrt(r * r - dy * dy));
            c.fill(x + inset, y + i, x + w - inset, y + i + 1, color);
            c.fill(x + inset, y + h - i - 1, x + w - inset, y + h - i, color);
        }
    }
}
