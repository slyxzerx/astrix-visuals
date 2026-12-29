package com.astrix;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/** The settings of one panel or feature; drawn inside a menu card or a popup. */
public final class Settings {
    private static final String[] ARMOR = {"Горизонтально", "Вертикально"};
    private final int panel;
    private final Features.Feature feature;
    private int x, y, w, active = -1;
    private boolean capturing;
    private final HandPanel hand;

    public Settings(Features.Feature feature) {
        this.panel = feature.panel();
        this.feature = panel >= 0 ? null : feature;
        this.hand = panel < 0 && feature.key().equals("hand") ? new HandPanel() : null;
    }

    public Settings(int panel) {
        this.panel = panel;
        this.feature = null;
        this.hand = null;
    }

    private List<String> labels() {
        List<String> labels = new ArrayList<>();
        if (panel >= 0) labels.addAll(List.of("Размер", "Прозрачность", "Размытие", "Тень: сила", "Тень: размытие", "Скругление"));
        else labels.addAll(List.of(feature.sliders()));
        labels.add("Цвет");
        return labels;
    }

    private String[] styles() {
        if (panel == Config.ARMOR) return ARMOR;
        return feature == null ? new String[0] : feature.styles();
    }

    private String styleKey() {
        return panel == Config.ARMOR ? "armor" : feature.key();
    }

    private boolean ownColor() {
        return feature != null && feature.key().equals("enchant");
    }

    private boolean zoom() {
        return feature != null && feature.key().equals("zoom");
    }

    public int height() {
        if (hand != null) return HandPanel.HEIGHT;
        return 6 + labels().size() * 17 + (styles().length > 0 ? 20 : 0) + (panel == Config.HOTBAR || zoom() ? 18 : 0);
    }

    private float value(int i) {
        if (i == labels().size() - 1) return ownColor() ? Config.num("enchantHue", Config.hue) : Config.hue;
        if (panel < 0) return Features.value(feature.key(), i);
        return switch (i) {
            case 0 -> (Config.size[panel] - 0.6f) / 1.2f;
            case 1 -> 1f - Config.opacity[panel];
            case 2 -> Config.blur[panel];
            case 3 -> Config.num("sh" + panel, 0.45f);
            case 4 -> Config.num("shb" + panel, 0.5f);
            default -> Config.num("round" + panel, Config.num("round", 0.5f));
        };
    }

    private void set(int i, float v) {
        if (i == labels().size() - 1 && ownColor()) Config.set("enchantHue", v);
        else if (i == labels().size() - 1) Config.hue = v;
        else if (panel < 0) Config.set(feature.key() + "." + i, v);
        else switch (i) {
            case 0 -> Config.size[panel] = 0.6f + v * 1.2f;
            case 1 -> Config.opacity[panel] = 1f - v;
            case 2 -> Config.blur[panel] = v;
            case 3 -> Config.set("sh" + panel, v);
            case 4 -> Config.set("shb" + panel, v);
            default -> Config.set("round" + panel, v);
        }
    }

    public void render(DrawContext c, int left, int top, int width) {
        if (hand != null) {
            hand.render(c, left, top, width);
            return;
        }
        x = left;
        y = top;
        w = width;
        int row = y + 4;
        String[] styles = styles();
        if (styles.length > 0) {
            Draw.round(c, x + 8, row - 3, w - 16, 16, 6, 0x22FFFFFF);
            String text = "‹  " + styles[Features.style(styleKey()) % styles.length] + "  ›";
            Draw.text(c, text, x + (w - Draw.width(text)) / 2, row + 1, Draw.WHITE);
            row += 20;
        }
        List<String> labels = labels();
        for (int i = 0; i < labels.size(); i++, row += 17) {
            Draw.text(c, labels.get(i), x + 8, row, Draw.MUTED);
            int track = w - 100;
            Draw.round(c, x + 90, row + 3, track, 4, 2, 0xFF3B3853);
            Draw.round(c, x + 90, row + 3, track * value(i), 4, 2, (Config.accent() & 0xFFFFFF) | 0x88000000);
            Draw.round(c, x + 90 + track * value(i) - 4, row + 1, 8, 8, 4, i == labels.size() - 1 ? java.awt.Color.HSBtoRGB(value(i), 0.5f, 1f) | 0xFF000000 : 0xFFFFFFFF);
        }
        if (panel == Config.HOTBAR) {
            Draw.text(c, "Анимация", x + 8, row + 1, Draw.MUTED);
            boolean anim = !Config.flag("hotbarStatic");
            Draw.round(c, x + w - 38, row, 28, 12, 6, anim ? Config.accent() : 0xFF3B3853);
            Draw.round(c, x + w - 36 + (anim ? 16 : 0), row + 2, 8, 8, 4, 0xFFFFFFFF);
        }
        if (zoom()) {
            String key = capturing ? "нажмите клавишу..."
                    : "Клавиша: " + InputUtil.fromKeyCode((int) Config.num("zoomKey", GLFW.GLFW_KEY_C), 0).getLocalizedText().getString();
            Draw.round(c, x + 8, row - 1, w - 16, 15, 6, 0x22FFFFFF);
            Draw.text(c, key, x + (w - Draw.width(key)) / 2, row + 2, Draw.WHITE);
        }
    }

    public void click(double mouseX, double mouseY, int button) {
        if (hand != null) {
            hand.click(mouseX, mouseY, button);
            return;
        }
        int row = y + 4;
        String[] styles = styles();
        if (styles.length > 0) {
            if (mouseY >= row - 4 && mouseY < row + 14) {
                int step = mouseX < x + w / 2.0 || button == 1 ? styles.length - 1 : 1;
                Config.set(styleKey() + ".style", (Features.style(styleKey()) + step) % styles.length);
                Config.save();
            }
            row += 20;
        }
        int count = labels().size();
        for (int i = 0; i < count; i++, row += 17) {
            if (button == 0 && mouseX >= x + 84 && mouseY >= row - 4 && mouseY < row + 13) {
                active = i;
                drag(mouseX);
            }
        }
        if (mouseY >= row - 2 && mouseY < row + 15) {
            if (panel == Config.HOTBAR) Config.toggle("hotbarStatic");
            if (zoom()) capturing = true;
        }
    }

    public void drag(double mouseX) {
        if (hand != null) hand.drag(mouseX);
        if (active >= 0) set(active, (float) Math.max(0, Math.min(1, (mouseX - x - 90) / (w - 100))));
    }

    public boolean release() {
        if (hand != null) return hand.release();
        if (active < 0) return false;
        active = -1;
        Config.save();
        return true;
    }

    /** Returns true when the key was taken as the new zoom key. */
    public boolean key(int keyCode) {
        if (!capturing) return false;
        if (keyCode != GLFW.GLFW_KEY_ESCAPE) {
            Config.set("zoomKey", keyCode);
            Config.save();
        }
        capturing = false;
        return true;
    }
}
