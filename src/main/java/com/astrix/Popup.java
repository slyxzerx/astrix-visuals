package com.astrix;

import net.minecraft.client.gui.DrawContext;

import java.util.ArrayList;
import java.util.List;

/** Right click settings of a panel or a feature. */
public final class Popup {
    private static final int W = 190;
    private static int panel = -1;
    private static Features.Feature feature;
    private static int x, y, active = -1;

    public static void open(int id, double mouseX, double mouseY, int screenW, int screenH) {
        panel = id;
        feature = null;
        place(mouseX, mouseY, screenW, screenH);
    }

    public static void open(Features.Feature f, double mouseX, double mouseY, int screenW, int screenH) {
        panel = f.panel();
        feature = f.panel() >= 0 ? null : f;
        place(mouseX, mouseY, screenW, screenH);
    }

    private static void place(double mouseX, double mouseY, int screenW, int screenH) {
        x = (int) Math.max(0, Math.min(mouseX, screenW - W));
        y = (int) Math.max(0, Math.min(mouseY, screenH - height()));
    }

    private static boolean visible() {
        return panel >= 0 || feature != null;
    }

    /** Slider labels; the colour slider is always last. */
    private static List<String> labels() {
        List<String> labels = new ArrayList<>();
        if (panel >= 0) {
            labels.add("Размер");
            labels.add("Прозрачность");
            labels.add("Размытие");
        } else {
            labels.addAll(List.of(feature.sliders()));
        }
        labels.add("Цвет");
        return labels;
    }

    private static boolean hasStyles() {
        return feature != null && feature.styles().length > 0;
    }

    private static int height() {
        return 26 + labels().size() * 18 + (hasStyles() ? 20 : 0) + (panel == Config.HOTBAR ? 18 : 0);
    }

    public static void close() {
        if (visible()) Config.save();
        panel = -1;
        feature = null;
        active = -1;
    }

    private static float value(int i) {
        if (i == labels().size() - 1) return Config.hue;
        if (panel < 0) return Features.value(feature.key(), i);
        if (i == 0) return (Config.size[panel] - 0.6f) / 1.2f;
        return i == 1 ? 1f - Config.opacity[panel] : Config.blur[panel];
    }

    private static void set(int i, float v) {
        if (i == labels().size() - 1) Config.hue = v;
        else if (panel < 0) Config.set(feature.key() + "." + i, v);
        else if (i == 0) Config.size[panel] = 0.6f + v * 1.2f;
        else if (i == 1) Config.opacity[panel] = 1f - v;
        else Config.blur[panel] = v;
    }

    public static void render(DrawContext c) {
        if (!visible()) return;
        c.getMatrices().push();
        c.getMatrices().translate(0f, 0f, 400f);
        Draw.round(c, x, y, W, height(), 8, 0xF6141226);
        Draw.text(c, panel >= 0 ? Config.NAMES[panel] : feature.name(), x + 8, y + 6, Config.accent());
        int row = y + 22;
        if (hasStyles()) {
            int style = Features.style(feature.key()) % feature.styles().length;
            Draw.round(c, x + 8, row - 2, W - 16, 16, 6, 0x22FFFFFF);
            String text = "‹  " + feature.styles()[style] + "  ›";
            Draw.text(c, text, x + (W - Draw.width(text)) / 2, row + 2, Draw.WHITE);
            row += 20;
        }
        List<String> labels = labels();
        for (int i = 0; i < labels.size(); i++, row += 18) {
            Draw.text(c, labels.get(i), x + 8, row, Draw.MUTED);
            Draw.round(c, x + 100, row + 3, 80, 4, 2, 0xFF3B3853);
            Draw.round(c, x + 100 + 80 * value(i) - 4, row + 1, 8, 8, 4, i == labels.size() - 1 ? Config.accent() : 0xFFFFFFFF);
        }
        if (panel == Config.HOTBAR) {
            Draw.text(c, "Анимация", x + 8, row, Draw.MUTED);
            boolean anim = !Config.flag("hotbarStatic");
            Draw.round(c, x + 152, row - 1, 28, 12, 6, anim ? Config.accent() : 0xFF3B3853);
            Draw.round(c, x + 154 + (anim ? 16 : 0), row + 1, 8, 8, 4, 0xFFFFFFFF);
        }
        c.getMatrices().pop();
    }

    public static boolean click(double mouseX, double mouseY, int button) {
        if (!visible()) return false;
        if (mouseX < x || mouseX > x + W || mouseY < y || mouseY > y + height()) {
            close();
            return false;
        }
        int row = y + 22;
        if (hasStyles()) {
            if (mouseY >= row - 3 && mouseY < row + 15) {
                int count = feature.styles().length;
                int step = mouseX < x + W / 2 ? count - 1 : 1;
                Config.set(feature.key() + ".style", (Features.style(feature.key()) + step) % count);
                Config.save();
            }
            row += 20;
        }
        for (int i = 0; i < labels().size(); i++, row += 18) {
            if (button == 0 && mouseX >= x + 94 && mouseY >= row - 4 && mouseY < row + 13) {
                active = i;
                drag(mouseX);
            }
        }
        if (panel == Config.HOTBAR && mouseY >= row - 4 && mouseY < row + 14) Config.toggle("hotbarStatic");
        return true;
    }

    public static void drag(double mouseX) {
        if (!visible() || active < 0) return;
        set(active, (float) Math.max(0, Math.min(1, (mouseX - x - 100) / 80)));
    }

    public static boolean release() {
        if (active < 0) return false;
        active = -1;
        Config.save();
        return true;
    }
}
