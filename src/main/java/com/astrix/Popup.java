package com.astrix;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/** Right click settings of a panel or a feature. */
public final class Popup {
    private static final int W = 204;
    private static final String[] ARMOR = {"Горизонтально", "Вертикально"};
    private static int panel = -1;
    private static Features.Feature feature;
    private static int x, y, active = -1;
    private static boolean capturing;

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
        capturing = false;
        x = (int) Math.max(0, Math.min(mouseX, screenW - W));
        y = (int) Math.max(0, Math.min(mouseY, screenH - height()));
    }

    private static boolean visible() {
        return panel >= 0 || feature != null;
    }

    private static List<String> labels() {
        List<String> labels = new ArrayList<>();
        if (panel >= 0) labels.addAll(List.of("Размер", "Прозрачность", "Размытие", "Тень: сила", "Тень: размытие"));
        else labels.addAll(List.of(feature.sliders()));
        labels.add("Цвет");
        return labels;
    }

    private static String[] styles() {
        if (panel == Config.ARMOR) return ARMOR;
        return feature == null ? new String[0] : feature.styles();
    }

    private static String styleKey() {
        return panel == Config.ARMOR ? "armor" : feature.key();
    }

    private static boolean zoom() {
        return feature != null && feature.key().equals("zoom");
    }

    private static int height() {
        return 28 + labels().size() * 17 + (styles().length > 0 ? 20 : 0) + (panel == Config.HOTBAR || zoom() ? 18 : 0);
    }

    public static void close() {
        if (visible()) Config.save();
        panel = -1;
        feature = null;
        active = -1;
        capturing = false;
    }

    private static float value(int i) {
        if (i == labels().size() - 1) return Config.hue;
        if (panel < 0) return Features.value(feature.key(), i);
        return switch (i) {
            case 0 -> (Config.size[panel] - 0.6f) / 1.2f;
            case 1 -> 1f - Config.opacity[panel];
            case 2 -> Config.blur[panel];
            case 3 -> Config.num("sh" + panel, 0.45f);
            default -> Config.num("shb" + panel, 0.5f);
        };
    }

    private static void set(int i, float v) {
        if (i == labels().size() - 1) Config.hue = v;
        else if (panel < 0) Config.set(feature.key() + "." + i, v);
        else switch (i) {
            case 0 -> Config.size[panel] = 0.6f + v * 1.2f;
            case 1 -> Config.opacity[panel] = 1f - v;
            case 2 -> Config.blur[panel] = v;
            case 3 -> Config.set("sh" + panel, v);
            default -> Config.set("shb" + panel, v);
        }
    }

    public static void render(DrawContext c) {
        if (!visible()) return;
        c.getMatrices().push();
        c.getMatrices().translate(0f, 0f, 400f);
        Draw.round(c, x, y, W, height(), 9, 0xF8141226);
        Draw.text(c, panel >= 0 ? Config.NAMES[panel] : feature.name(), x + 8, y + 7, Config.accent());
        int row = y + 24;
        String[] styles = styles();
        if (styles.length > 0) {
            Draw.round(c, x + 8, row - 3, W - 16, 16, 6, 0x22FFFFFF);
            String text = "‹  " + styles[Features.style(styleKey()) % styles.length] + "  ›";
            Draw.text(c, text, x + (W - Draw.width(text)) / 2, row + 1, Draw.WHITE);
            row += 20;
        }
        List<String> labels = labels();
        for (int i = 0; i < labels.size(); i++, row += 17) {
            Draw.text(c, labels.get(i), x + 8, row, Draw.MUTED);
            Draw.round(c, x + 108, row + 3, 86, 4, 2, 0xFF3B3853);
            Draw.round(c, x + 108 + 86 * value(i) - 4, row + 1, 8, 8, 4, i == labels.size() - 1 ? Config.accent() : 0xFFFFFFFF);
        }
        if (panel == Config.HOTBAR) {
            Draw.text(c, "Анимация", x + 8, row + 1, Draw.MUTED);
            boolean anim = !Config.flag("hotbarStatic");
            Draw.round(c, x + 166, row, 28, 12, 6, anim ? Config.accent() : 0xFF3B3853);
            Draw.round(c, x + 168 + (anim ? 16 : 0), row + 2, 8, 8, 4, 0xFFFFFFFF);
        }
        if (zoom()) {
            String key = capturing ? "нажмите клавишу..."
                    : "Клавиша: " + InputUtil.fromKeyCode((int) Config.num("zoomKey", GLFW.GLFW_KEY_C), 0).getLocalizedText().getString();
            Draw.round(c, x + 8, row - 1, W - 16, 15, 6, 0x22FFFFFF);
            Draw.text(c, key, x + (W - Draw.width(key)) / 2, row + 2, Draw.WHITE);
        }
        c.getMatrices().pop();
    }

    /** Returns true when the key was taken as the new zoom key. */
    public static boolean key(int keyCode) {
        if (!capturing) return false;
        if (keyCode != GLFW.GLFW_KEY_ESCAPE) {
            Config.set("zoomKey", keyCode);
            Config.save();
        }
        capturing = false;
        return true;
    }

    public static boolean click(double mouseX, double mouseY, int button) {
        if (!visible()) return false;
        if (mouseX < x || mouseX > x + W || mouseY < y || mouseY > y + height()) {
            close();
            return false;
        }
        int row = y + 24;
        String[] styles = styles();
        if (styles.length > 0) {
            if (mouseY >= row - 4 && mouseY < row + 14) {
                int step = mouseX < x + W / 2.0 || button == 1 ? styles.length - 1 : 1;
                Config.set(styleKey() + ".style", (Features.style(styleKey()) + step) % styles.length);
                Config.save();
            }
            row += 20;
        }
        for (int i = 0; i < labels().size(); i++, row += 17) {
            if (button == 0 && mouseX >= x + 102 && mouseY >= row - 4 && mouseY < row + 13) {
                active = i;
                drag(mouseX);
            }
        }
        if (mouseY >= row - 2 && mouseY < row + 15) {
            if (panel == Config.HOTBAR) Config.toggle("hotbarStatic");
            if (zoom()) capturing = true;
        }
        return true;
    }

    public static void drag(double mouseX) {
        if (!visible() || active < 0) return;
        set(active, (float) Math.max(0, Math.min(1, (mouseX - x - 108) / 86)));
    }

    public static boolean release() {
        if (active < 0) return false;
        active = -1;
        Config.save();
        return true;
    }
}
