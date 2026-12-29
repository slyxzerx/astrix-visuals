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
        float thick = 0.5f + Features.value("crosshair", 2) * 2.5f;
        float spread = Features.value("crosshair", 3) * 12;
        Config.use("crosshair");
        int color = Config.accent();
        Config.use(null);
        int style = Features.style("crosshair");
        float ready = MinecraftClient.getInstance().player.getAttackCooldownProgress(0f);
        // The parts fly apart on a swing and come back as the attack recharges
        gap += (1f - ready) * spread;
        if (style == 0) {
            float d = length * 0.5f + thick + (1f - ready) * spread * 0.5f;
            Draw.round(c, x - d / 2, y - d / 2, d, d, d / 2, color);
        } else if (style == 2) {
            Draw.ring(c, x, y, length * 0.6f + gap, thick, color);
        } else if (style == 4) {
            for (float i = 0; i < length; i += 0.5f) {
                Draw.round(c, x - i - thick / 2, y + gap * 0.5f + i, thick, thick, 0, color);
                Draw.round(c, x + i - thick / 2, y + gap * 0.5f + i, thick, thick, 0, color);
            }
        } else {
            Draw.round(c, x - gap - length, y - thick / 2, length, thick, 0, color);
            Draw.round(c, x + gap, y - thick / 2, length, thick, 0, color);
            Draw.round(c, x - thick / 2, y + gap, thick, length, 0, color);
            if (style == 1) Draw.round(c, x - thick / 2, y - gap - length, thick, length, 0, color);
        }
        if (ready < 1f) {
            float below = y + gap + length + 4;
            Draw.round(c, x - 8, below, 16, 2, 1, 0x66000000);
            Draw.round(c, x - 8, below, 16 * ready, 2, 1, color);
        }
        return true;
    }
}
