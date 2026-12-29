package com.astrix;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Util;

public final class Hotbar {
    private static float selector;
    private static long lastTime;

    public static boolean render(DrawContext c) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.player.isSpectator()) return false;
        int id = Config.HOTBAR;
        float k = Config.size[id];
        int w = 184;
        int h = 22;
        int x = Math.round((c.getScaledWindowWidth() - w * k) / 2);
        int y = Math.round(c.getScaledWindowHeight() - (h + 1) * k);
        int[] b = Hud.BOUNDS[id];
        b[0] = x;
        b[1] = y;
        b[2] = Math.round(w * k);
        b[3] = Math.round(h * k);

        int selected = mc.player.getInventory().selectedSlot;
        long now = Util.getMeasuringTimeMs();
        float step = 1f - (float) Math.exp(-(now - lastTime) / 55.0);
        lastTime = now;
        selector = !Config.flag("hotbarStatic") ? selector + (selected - selector) * step : selected;

        Draw.begin(c, x, y, k);
        Draw.rounding(Config.num("round" + id, Config.num("round", 0.5f)));
        Draw.blur(c, 0, 0, w, h, 7, Config.blur[id]);
        Draw.round(c, 0, 0, w, h, 7, Config.background(Config.opacity[id]));
        Config.use("p" + Config.HOTBAR);
        Draw.round(c, 2 + selector * 20, 1, 20, 20, 6, (Config.accent() & 0xFFFFFF) | 0x66000000);
        Draw.round(c, 7 + selector * 20, 19, 10, 2, 1, Config.accent());
        Config.use(null);
        for (int i = 0; i < 9; i++) slot(c, mc, mc.player.getInventory().main.get(i), 4 + i * 20, 3);
        ItemStack off = mc.player.getOffHandStack();
        if (!off.isEmpty()) {
            Draw.round(c, -26, 0, 22, 22, 7, Config.background(Config.opacity[id]));
            slot(c, mc, off, -23, 3);
        }
        Draw.end(c);
        return true;
    }

    private static void slot(DrawContext c, MinecraftClient mc, ItemStack stack, int x, int y) {
        if (stack.isEmpty()) return;
        c.drawItem(stack, x, y);
        c.drawStackOverlay(mc.textRenderer, stack, x, y);
    }
}
