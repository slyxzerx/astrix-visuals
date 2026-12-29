package com.astrix;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

public final class Crosshair {
    public static boolean render(DrawContext c) {
        if (!MinecraftClient.getInstance().options.getPerspective().isFirstPerson()) return false;
        float x = c.getScaledWindowWidth() / 2f;
        float y = c.getScaledWindowHeight() / 2f;
        float length = 2 + Features.value("crosshair", 0) * 8;
        float gap = Features.value("crosshair", 1) * 6;
        int color = Config.accent();
        int style = Features.style("crosshair");
        if (style == 0) {
            float d = length * 0.7f;
            Draw.round(c, x - d / 2, y - d / 2, d, d, d / 2, color);
        } else if (style == 2) {
            float r = length + gap * 0.5f;
            for (int i = 0; i < 48; i++) {
                double a = Math.PI * 2 * i / 48;
                Draw.round(c, x + (float) Math.cos(a) * r - 0.5f, y + (float) Math.sin(a) * r - 0.5f, 1, 1, 0.5f, color);
            }
        } else {
            Draw.round(c, x - gap - length, y - 0.5f, length, 1, 0, color);
            Draw.round(c, x + gap, y - 0.5f, length, 1, 0, color);
            Draw.round(c, x - 0.5f, y + gap, 1, length, 0, color);
            if (style == 1) Draw.round(c, x - 0.5f, y - gap - length, 1, length, 0, color);
        }
        return true;
    }
}
