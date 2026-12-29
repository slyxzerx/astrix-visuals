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
        if (colored()) labels.add(menuColor() ? "Цвет меню" : "Цвет");
        return labels;
    }

    private String[] styles() {
        if (panel == Config.ARMOR) return ARMOR;
        return feature == null ? new String[0] : feature.styles();
    }

    private String styleKey() {
        return panel == Config.ARMOR ? "armor" : feature.key();
    }

    private static final java.util.Set<String> COLORED = java.util.Set.of("blockOverlay", "chinaHat", "crosshair", "enchant",
            "hitBubble", "hitColor", "hitbox", "jumpCircle", "nimb", "targetEsp", "trails", "particles", "weather",
            "puddles", "sky", "fog", "lowHp", "killEffect", "glow");

    private boolean colored() {
        return panel >= 0 || COLORED.contains(feature.key());
    }

    private String colorKey() {
        return panel >= 0 ? "p" + panel : feature.key();
    }

    /** The interface glow keeps the colour of the whole menu. */
    private boolean menuColor() {
        return panel < 0 && feature.key().equals("glow");
    }

    private String[] extra() {
        return feature == null ? null : Features.extra(feature.key());
    }

    /** Slider number that is the colour, or -1. */
    private int colorRow() {
        return colored() ? labels().size() - 1 : -1;
    }

    private boolean zoom() {
        return feature != null && feature.key().equals("zoom");
    }

    public int height() {
        if (hand != null) return HandPanel.HEIGHT;
        return 6 + labels().size() * 17 + (styles().length > 0 ? 20 : 0) + (extra() != null ? 20 : 0) + (panel == Config.HOTBAR || zoom() ? 18 : 0);
    }

    private float value(int i) {
        if (i == colorRow()) return menuColor() ? Config.hue : Config.hueOf(colorKey());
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
        if (i == colorRow() && menuColor()) Config.hue = v;
        else if (i == colorRow()) Config.set(colorKey() + ".hue", v);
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

    /** Particle sliders show the real number. */
    private String caption(String label, int i) {
        if (feature == null || !feature.key().equals("particles")) return label;
        if (i == 0) return label + " " + (20 + (int) (value(i) * 1400));
        if (i == 2) return label + " " + (int) (value(i) * 3000);
        if (i == 3) return label + " " + (int) (value(i) * 80);
        return label;
    }

    public void render(DrawContext c, int left, int top, int width) {
        Config.use(colorKey());
        draw(c, left, top, width);
        Config.use(null);
    }

    private void draw(DrawContext c, int left, int top, int width) {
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
        String[] extra = extra();
        if (extra != null) {
            Draw.round(c, x + 8, row - 3, w - 16, 16, 6, 0x22FFFFFF);
            String text = "‹  " + extra[1 + Features.style(extra[0]) % (extra.length - 1)] + "  ›";
            Draw.text(c, text, x + (w - Draw.width(text)) / 2, row + 1, Draw.WHITE);
            row += 20;
        }
        List<String> labels = labels();
        for (int i = 0; i < labels.size(); i++, row += 17) {
            Draw.text(c, caption(labels.get(i), i), x + 8, row, Draw.MUTED);
            int track = w - 100;
            if (i == colorRow()) {
                // A rainbow track, so any colour can be picked at a glance
                for (int k = 0; k < 24; k++) {
                    Draw.round(c, x + 90 + track * k / 24f, row + 3, track / 24f + 0.6f, 4, 0,
                            java.awt.Color.HSBtoRGB(k / 23f, 0.6f, 1f) | 0xFF000000);
                }
            } else {
                Draw.round(c, x + 90, row + 3, track, 4, 2, 0xFF3B3853);
                Draw.round(c, x + 90, row + 3, track * value(i), 4, 2, (Config.accent() & 0xFFFFFF) | 0x88000000);
            }
            int knob = i == colorRow() ? java.awt.Color.HSBtoRGB(value(i), 0.6f, 1f) | 0xFF000000 : 0xFFFFFFFF;
            Draw.round(c, x + 90 + track * value(i) - 4, row + 1, 8, 8, 4, knob);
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
        String[] extra = extra();
        if (extra != null) {
            if (mouseY >= row - 4 && mouseY < row + 14) {
                int n = extra.length - 1;
                int step = mouseX < x + w / 2.0 || button == 1 ? n - 1 : 1;
                Config.set(extra[0] + ".style", (Features.style(extra[0]) + step) % n);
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
