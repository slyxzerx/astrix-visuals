package com.astrix;

import net.minecraft.client.gui.DrawContext;

/** Settings of Custom Hand, used by both the menu card and the chat popup. */
final class HandPanel {
    private static final int HEIGHT = 130;
    private boolean open;
    private int picker = -1;
    private float hueNow, satNow, valNow;
    private static final String[] TABS = {"Правая", "Левая", "Эффект"};
    private static int tab;
    private int x, y, w, active = -1;

    int height() {
        return HEIGHT + (tab == 2 && open ? Settings.PICKER : 0);
    }

    private int color() {
        if (!Config.text("handfx.rgb", "").isEmpty()) return Config.colorOf("handfx");
        return java.awt.Color.HSBtoRGB(Config.num("handHue", Config.hue), 0.6f, 1f);
    }

    private String[] labels() {
        if (tab == 0) return new String[]{"Размер", "Смещение X", "Смещение Y", "Смещение Z", "Сила взмаха", "Скор. взмаха"};
        if (tab == 1) return new String[]{"Размер", "Смещение X", "Смещение Y", "Смещение Z"};
        return new String[]{"Шейдер", "Обводка", "", "Цвет", "Яркость", "Толщина"};
    }

    /** Setting behind a slider row. Tabs name the main and the off hand. */
    private String key(int row) {
        if (tab == 2) return row == 3 ? "handHue" : row == 4 ? "handAlpha" : "handWidth";
        if (row == 4) return "handPower";
        if (row == 5) return "handSpeed";
        int[] order = {3, 0, 1, 2};
        return "hand." + (tab * 4 + order[row]);
    }

    private float value(int row) {
        float fallback = tab == 2 ? (row == 3 ? Config.hue : row == 5 ? 0.4f : 0.5f) : 0.5f;
        return Config.num(key(row), fallback);
    }

    private boolean slider(int row) {
        return tab != 2 || row >= 3;
    }

    void render(DrawContext c, int left, int top, int width) {
        x = left;
        y = top;
        w = width;
        int part = (w - 16) / 3;
        for (int i = 0; i < 3; i++) {
            int bx = x + 8 + i * part;
            Draw.round(c, bx, y + 2, part - 2, 14, 6, i == tab ? Config.accent() : 0x22FFFFFF);
            Draw.text(c, TABS[i], bx + (part - 2 - Draw.width(TABS[i])) / 2, y + 5, i == tab ? 0xFF100C24 : Draw.WHITE);
        }
        String[] labels = labels();
        for (int i = 0, row = y + 22; i < labels.length; i++, row += 17) {
            if (tab == 2 && i == 2) {
                Draw.round(c, x + 8, row - 3, w - 16, 15, 6, 0x22FFFFFF);
                String text = "‹  " + HandFx.SHADERS[(int) Config.num("handShader.style", 0) % HandFx.SHADERS.length] + "  ›";
                Draw.text(c, text, x + (w - Draw.width(text)) / 2, row + 1, Draw.WHITE);
                continue;
            }
            Draw.text(c, labels[i], x + 8, row, Draw.MUTED);
            if (tab == 2 && i == 3) {
                Draw.round(c, x + w - 44, row - 2, 36, 12, 5, open ? 0xFFFFFFFF : 0x66FFFFFF);
                Draw.round(c, x + w - 43, row - 1, 34, 10, 4, color() | 0xFF000000);
                continue;
            }
            if (slider(i)) {
                int track = w - 100;
                float v = value(i);
                Draw.round(c, x + 90, row + 3, track, 4, 2, 0xFF3B3853);
                Draw.round(c, x + 90, row + 3, track * v, 4, 2, (Config.accent() & 0xFFFFFF) | 0x88000000);
                Draw.round(c, x + 90 + track * v - 4, row + 1, 8, 8, 4, 0xFFFFFFFF);
            } else {
                boolean on = Config.flag(i == 0 ? "handShader" : "handOutline");
                Draw.round(c, x + w - 38, row - 1, 28, 12, 6, on ? Config.accent() : 0xFF3B3853);
                Draw.round(c, x + w - 36 + (on ? 16 : 0), row + 1, 8, 8, 4, 0xFFFFFFFF);
            }
        }
        if (tab == 2 && open) Settings.palette(c, x + 8, y + HEIGHT, w - 16, hueNow, satNow, valNow);
    }

    void click(double mouseX, double mouseY, int button) {
        if (mouseY >= y && mouseY < y + 18) {
            int i = (int) ((mouseX - x - 8) / ((w - 16) / 3));
            tab = Math.max(0, Math.min(2, i));
            return;
        }
        if (tab == 2 && open && mouseY >= y + HEIGHT - 4) {
            int top = y + HEIGHT;
            if (mouseY < top + 10) {
                int n = (int) Math.floor((mouseX - x - 8) / ((w - 16) / (double) Settings.PRESETS.length));
                if (n >= 0 && n < Settings.PRESETS.length) {
                    Config.setColor("handfx.rgb", Settings.PRESETS[n]);
                    Config.save();
                    open = false;
                }
                return;
            }
            if (mouseY >= top + 12 && mouseY < top + 62) picker = 0;
            else if (mouseY >= top + 64 && mouseY < top + 78) picker = 1;
            if (picker >= 0) drag(mouseX, mouseY);
            return;
        }
        String[] labels = labels();
        for (int i = 0, row = y + 22; i < labels.length; i++, row += 17) {
            if (mouseY < row - 4 || mouseY >= row + 13) continue;
            if (tab == 2 && i == 3) {
                open = !open;
                if (open) {
                    int rgb = color();
                    float[] hsb = java.awt.Color.RGBtoHSB(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, null);
                    hueNow = hsb[0];
                    satNow = hsb[1];
                    valNow = hsb[2];
                }
            } else if (!slider(i)) {
                if (i == 2) {
                    int n = HandFx.SHADERS.length;
                    int step = mouseX < x + w / 2.0 || button == 1 ? n - 1 : 1;
                    Config.set("handShader.style", ((int) Config.num("handShader.style", 0) + step) % n);
                    Config.save();
                } else Config.toggle(i == 0 ? "handShader" : "handOutline");
            } else if (button == 0 && mouseX >= x + 84) {
                active = i;
                drag(mouseX, mouseY);
            }
        }
    }

    void drag(double mouseX, double mouseY) {
        if (active >= 0) Config.set(key(active), share((mouseX - x - 90) / (w - 100)));
        if (picker < 0) return;
        float across = share((mouseX - x - 8) / (w - 16));
        if (picker == 1) hueNow = across;
        else {
            satNow = across;
            valNow = 1 - share((mouseY - y - HEIGHT - 12) / 48);
        }
        Config.setColor("handfx.rgb", java.awt.Color.HSBtoRGB(hueNow, satNow, valNow));
    }

    private static float share(double v) {
        return (float) Math.max(0, Math.min(1, v));
    }

    boolean release() {
        if (active < 0 && picker < 0) return false;
        active = -1;
        picker = -1;
        Config.save();
        return true;
    }
}
