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
    /** Settings of the switches inside a group card. */
    private final List<Settings> kids = new ArrayList<>();
    private final List<Features.Feature> children = new ArrayList<>();
    /** Colour row that has its palette open, and what the mouse is dragging in it. */
    private int picking = -1, picker = -1;
    private float hueNow, satNow, valNow;
    static final int PICKER = 82;
    static final int[] PRESETS = {0xFFFFFF, 0x000000, 0x808080, 0xFF3030, 0xFF9020, 0xFFE030, 0x40FF50, 0x30D0FF, 0x4060FF, 0xB050FF, 0xFF50B0, 0x0E0D1A};

    private record Paint(String label, String key, boolean back) {
        int color() {
            return back ? Config.backOf(key) : Config.colorOf(key);
        }

        String entry() {
            return key + (back ? ".bg" : ".rgb");
        }
    }

    private List<Paint> paints() {
        if (panel >= 0) return List.of(new Paint("Цвет", "p" + panel, false), new Paint("Цвет фона", "p" + panel, true));
        String key = feature.key();
        if (key.equals("sky")) return List.of(new Paint("Цвет", key, false), new Paint("Цвет 2", "sky.second", false));
        if (key.equals("glow")) return List.of(new Paint("Цвет меню", "menu", false), new Paint("Фон меню", "menu", true));
        if (key.equals("hitRange")) return List.of(new Paint("Цвет", key, false), new Paint("Можно ударить", "hitRange.hit", false));
        return COLORED.contains(key) ? List.of(new Paint("Цвет", key, false)) : List.of();
    }

    public Settings(Features.Feature feature) {
        this.panel = feature.panel();
        this.feature = panel >= 0 ? null : feature;
        this.hand = panel < 0 && feature.key().equals("hand") ? new HandPanel() : null;
        String[] inside = panel < 0 ? Features.children(feature.key()) : null;
        if (inside != null) {
            for (String key : inside) {
                children.add(Features.find(key));
                kids.add(new Settings(Features.find(key)));
            }
        }
    }

    public Settings(int panel) {
        this.panel = panel;
        this.feature = null;
        this.hand = null;
    }

    private List<String> labels() {
        List<String> labels = new ArrayList<>();
        if (panel >= 0) labels.addAll(List.of("Размер", "Прозрачность", "Размытие", "Тень: сила", "Тень: размытие", "Скругление"));
        else if (swords()) labels.addAll(List.of("Размер", "Расстояние", "Высота", "Покачивание", "Количество", "Сияние"));
        else labels.addAll(List.of(feature.sliders()));
        return labels;
    }

    private String[] styles() {
        if (panel == Config.ARMOR) return ARMOR;
        if (panel == Config.TARGET) return new String[]{"Обычный", "Неоновый"};
        return feature == null ? new String[0] : feature.styles();
    }

    private String styleKey() {
        return panel == Config.ARMOR ? "armor" : panel == Config.TARGET ? "targethud" : feature.key();
    }

    private static final java.util.Set<String> COLORED = java.util.Set.of("blockOverlay", "chinaHat", "crosshair", "enchant",
            "hitBubble", "hitColor", "hitRange", "hitbox", "jumpCircle", "nimb", "targetEsp", "trails", "particles", "weather",
            "puddles", "sky", "fog", "lowHp", "killEffect", "glow");

    private String colorKey() {
        if (panel >= 0) return "p" + panel;
        return feature.key().equals("glow") ? "menu" : feature.key();
    }

    private String[] extra() {
        return feature == null ? null : Features.extra(feature.key());
    }

    /** The flying swords keep their own slider values. */
    private boolean swords() {
        return feature != null && feature.key().equals("trails") && Features.style("trails") == 6;
    }

    private boolean zoom() {
        return feature != null && feature.key().equals("zoom");
    }

    public int height() {
        if (hand != null) return hand.height();
        if (!kids.isEmpty()) {
            int total = 4;
            for (int i = 0; i < kids.size(); i++) total += 17 + (children.get(i).on() ? kids.get(i).height() : 0);
            return total;
        }
        return paints().size() * 17 + (picking >= 0 ? PICKER : 0) + 6 + labels().size() * 17 + (styles().length > 0 ? 20 : 0) + (extra() != null ? 20 : 0) + (panel == Config.HOTBAR || zoom() ? 18 : 0);
    }

    private float value(int i) {
        if (swords()) return Config.num("swords." + i, WorldFx.SWORD_DEFAULTS[i]);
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
        if (swords()) Config.set("swords." + i, v);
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
        if (!kids.isEmpty()) {
            int line = y + 4;
            for (int i = 0; i < kids.size(); i++) {
                Features.Feature child = children.get(i);
                boolean on = child.on();
                Draw.text(c, child.name(), x + 8, line + 1, on ? Draw.WHITE : Draw.MUTED);
                Draw.round(c, x + w - 34, line, 26, 11, 5.5f, on ? Config.accent() : 0xFF3B3853);
                Draw.round(c, x + w - 32 + (on ? 15 : 0), line + 2, 7, 7, 3.5f, 0xFFFFFFFF);
                line += 17;
                if (on) {
                    kids.get(i).render(c, x, line, w);
                    Config.use(colorKey());
                    line += kids.get(i).height();
                }
            }
            return;
        }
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
            Draw.round(c, x + 90, row + 3, track, 4, 2, 0xFF3B3853);
            Draw.round(c, x + 90, row + 3, track * value(i), 4, 2, (Config.accent() & 0xFFFFFF) | 0x88000000);
            Draw.round(c, x + 90 + track * value(i) - 4, row + 1, 8, 8, 4, 0xFFFFFFFF);
        }
        List<Paint> paints = paints();
        for (int i = 0; i < paints.size(); i++) {
            Draw.text(c, paints.get(i).label(), x + 8, row, Draw.MUTED);
            Draw.round(c, x + w - 44, row - 2, 36, 12, 5, picking == i ? 0xFFFFFFFF : 0x66FFFFFF);
            Draw.round(c, x + w - 43, row - 1, 34, 10, 4, paints.get(i).color());
            row += 17;
            if (picking == i) {
                palette(c, row);
                row += PICKER;
            }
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
        if (!kids.isEmpty()) {
            int line = y + 4;
            for (int i = 0; i < kids.size(); i++) {
                Features.Feature child = children.get(i);
                if (mouseY >= line - 3 && mouseY < line + 14) {
                    child.toggle();
                    return;
                }
                line += 17;
                if (child.on()) {
                    int tall = kids.get(i).height();
                    if (mouseY >= line - 3 && mouseY < line + tall - 3) kids.get(i).click(mouseX, mouseY, button);
                    line += tall;
                }
            }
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
                drag(mouseX, mouseY);
            }
        }
        List<Paint> paints = paints();
        for (int i = 0; i < paints.size(); i++) {
            if (mouseY >= row - 4 && mouseY < row + 13) {
                picking = picking == i ? -1 : i;
                if (picking >= 0) {
                    int rgb = paints.get(i).color();
                    float[] hsb = java.awt.Color.RGBtoHSB(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, null);
                    hueNow = hsb[0];
                    satNow = hsb[1];
                    valNow = hsb[2];
                }
                return;
            }
            row += 17;
            if (picking == i) {
                if (mouseY >= row - 4 && mouseY < row + 10) {
                    int n = (int) Math.floor((mouseX - x - 8) / ((w - 16) / (double) PRESETS.length));
                    if (n >= 0 && n < PRESETS.length) {
                        Config.setColor(paints.get(i).entry(), PRESETS[n]);
                        Config.save();
                        picking = -1;
                    }
                    return;
                }
                if (mouseY >= row + 12 && mouseY < row + 62) picker = 0;
                else if (mouseY >= row + 64 && mouseY < row + 78) picker = 1;
                pickTop = row;
                if (picker >= 0) drag(mouseX, mouseY);
                row += PICKER;
            }
        }
        if (mouseY >= row - 2 && mouseY < row + 15) {
            if (panel == Config.HOTBAR) Config.toggle("hotbarStatic");
            if (zoom()) capturing = true;
        }
    }

    private int pickTop;

    private void palette(DrawContext c, int row) {
        palette(c, x + 8, row, w - 16, hueNow, satNow, valNow);
    }

    /** Ready colours, a saturation and brightness field, and a hue bar. */
    static void palette(DrawContext c, float left, int row, float wide, float hue, float sat, float val) {
        float step = wide / PRESETS.length;
        for (int i = 0; i < PRESETS.length; i++) {
            Draw.round(c, left + i * step, row - 2, step - 2, 10, 4, 0x66FFFFFF);
            Draw.round(c, left + i * step + 0.7f, row - 1.3f, step - 3.4f, 8.6f, 3.5f, 0xFF000000 | PRESETS[i]);
        }
        // White to colour across, fading to black downwards
        int strips = 120;
        for (int i = 0; i < strips; i++) {
            Draw.gradient(c, left + wide * i / strips, row + 12, wide / strips, 48,
                    java.awt.Color.HSBtoRGB(hue, i / (strips - 1f), 1f) | 0xFF000000, 0xFF000000);
            int pure = java.awt.Color.HSBtoRGB(i / (float) strips, 1f, 1f) | 0xFF000000;
            Draw.gradient(c, left + wide * i / strips, row + 66, wide / strips, 8, pure, pure);
        }
        Draw.ring(c, left + wide * sat, row + 12 + 48 * (1 - val), 4, 1.3f, val > 0.6f ? 0xFF000000 : 0xFFFFFFFF);
        Draw.round(c, left + wide * hue - 2, row + 64, 4, 12, 2, 0xFFFFFFFF);
    }

    private static float share(double v) {
        return (float) Math.max(0, Math.min(1, v));
    }

    public void drag(double mouseX, double mouseY) {
        if (hand != null) hand.drag(mouseX, mouseY);
        for (Settings kid : kids) kid.drag(mouseX, mouseY);
        if (active >= 0) set(active, share((mouseX - x - 90) / (w - 100)));
        if (picker >= 0 && picking >= 0 && picking < paints().size()) {
            float across = share((mouseX - x - 8) / (w - 16));
            if (picker == 1) hueNow = across;
            else {
                satNow = across;
                valNow = 1 - share((mouseY - pickTop - 12) / 48);
            }
            Config.setColor(paints().get(picking).entry(), java.awt.Color.HSBtoRGB(hueNow, satNow, valNow));
        }
    }

    public boolean release() {
        if (hand != null) return hand.release();
        boolean used = false;
        for (Settings kid : kids) used |= kid.release();
        if (active < 0 && picker < 0) return used;
        active = -1;
        picker = -1;
        Config.save();
        return true;
    }

    /** Returns true when the key was taken as the new zoom key. */
    public boolean key(int keyCode) {
        for (Settings kid : kids) if (kid.key(keyCode)) return true;
        if (!capturing) return false;
        if (keyCode != GLFW.GLFW_KEY_ESCAPE) {
            Config.set("zoomKey", keyCode);
            Config.save();
        }
        capturing = false;
        return true;
    }
}
