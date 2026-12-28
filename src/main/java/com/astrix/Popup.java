package com.astrix;

import net.minecraft.client.gui.DrawContext;

/** Right click settings of one panel. Used in the chat editor and in the menu. */
public final class Popup {
    private static final int W = 170;
    private static final String[] LABELS = {"Размер", "Прозрачность", "Размытие", "Цвет"};
    public static int target = -1;
    private static int x, y, active = -1;

    private static int height() {
        return target == Config.HOTBAR ? 122 : 104;
    }

    public static void open(int id, double mouseX, double mouseY, int screenW, int screenH) {
        target = id;
        x = (int) Math.max(0, Math.min(mouseX, screenW - W));
        y = (int) Math.max(0, Math.min(mouseY, screenH - height()));
    }

    public static void close() {
        if (target >= 0) Config.save();
        target = -1;
        active = -1;
    }

    /** Slider position 0..1. The transparency slider is the reverse of opacity. */
    private static float value(int i) {
        if (i == 0) return (Config.size[target] - 0.6f) / 1.2f;
        if (i == 1) return 1f - Config.opacity[target];
        return i == 2 ? Config.blur[target] : Config.hue;
    }

    private static void set(int i, float v) {
        if (i == 0) Config.size[target] = 0.6f + v * 1.2f;
        if (i == 1) Config.opacity[target] = 1f - v;
        if (i == 2) Config.blur[target] = v;
        if (i == 3) Config.hue = v;
    }

    public static void render(DrawContext c) {
        if (target < 0) return;
        c.getMatrices().push();
        c.getMatrices().translate(0f, 0f, 400f);
        Draw.round(c, x, y, W, height(), 8, 0xF2141226);
        Draw.text(c, Config.NAMES[target], x + 8, y + 6, Config.accent());
        for (int i = 0; i < LABELS.length; i++) {
            int sy = y + 22 + i * 20;
            Draw.text(c, LABELS[i], x + 8, sy, Draw.MUTED);
            int tx = x + 82;
            Draw.round(c, tx, sy + 3, 80, 4, 2, 0xFF3B3853);
            Draw.round(c, tx + 80 * value(i) - 4, sy + 1, 8, 8, 4, i == 3 ? Config.accent() : 0xFFFFFFFF);
        }
        if (target == Config.HOTBAR) {
            Draw.text(c, "Анимация", x + 8, y + 103, Draw.MUTED);
            Draw.round(c, x + 134, y + 101, 28, 12, 6, Config.hotbarAnimation ? Config.accent() : 0xFF3B3853);
            Draw.round(c, x + 136 + (Config.hotbarAnimation ? 16 : 0), y + 103, 8, 8, 4, 0xFFFFFFFF);
        }
        c.getMatrices().pop();
    }

    public static boolean click(double mouseX, double mouseY, int button) {
        if (target < 0) return false;
        if (mouseX < x || mouseX > x + W || mouseY < y || mouseY > y + height()) {
            close();
            return false;
        }
        for (int i = 0; i < LABELS.length; i++) {
            int sy = y + 22 + i * 20;
            if (button == 0 && mouseX >= x + 76 && mouseY >= sy - 4 && mouseY < sy + 14) {
                active = i;
                drag(mouseX);
            }
        }
        if (button == 0 && target == Config.HOTBAR && mouseY >= y + 99 && mouseY < y + 116) {
            Config.hotbarAnimation = !Config.hotbarAnimation;
            Config.save();
        }
        return true;
    }

    public static void drag(double mouseX) {
        if (target < 0 || active < 0) return;
        set(active, (float) Math.max(0, Math.min(1, (mouseX - x - 82) / 80)));
    }

    public static boolean release() {
        if (active < 0) return false;
        active = -1;
        Config.save();
        return true;
    }
}
