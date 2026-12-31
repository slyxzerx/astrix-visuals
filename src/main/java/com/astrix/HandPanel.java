package com.astrix;

import net.minecraft.client.gui.DrawContext;

/** Settings of Custom Hand as one column with sections, used by the menu card and the chat window. */
final class HandPanel {
    private static final int ROW = 13;
    private static final String[] ANIMS = {"Обычная", "Вращение", "Разрез", "Пульс", "Толчок"};

    private enum Kind { HEAD, CHECK, PICK, SLIDER, COLOR }

    private record Item(Kind kind, String label, String key, float fallback) {}

    private static final Item[] ITEMS = {
            new Item(Kind.CHECK, "Включено", "hand", 0),
            new Item(Kind.PICK, "Анимация", "handAnim", 0),
            new Item(Kind.SLIDER, "Скор. анимации", "handSpeed", 0.5f),
            new Item(Kind.SLIDER, "Сила взмаха", "handPower", 0.5f),
            new Item(Kind.HEAD, "Шейдер", "", 0),
            new Item(Kind.CHECK, "Шейдер", "handShader", 0),
            new Item(Kind.PICK, "Вариант", "handShader.style", 0),
            new Item(Kind.CHECK, "Обводка", "handOutline", 0),
            new Item(Kind.CHECK, "След руки", "handTrail", 0),
            new Item(Kind.CHECK, "Только шейдер", "handOnly", 0),
            new Item(Kind.SLIDER, "Скор. шейдера", "handShaderSpeed", 0.5f),
            new Item(Kind.SLIDER, "Прозрачность", "handAlpha", 0.5f),
            new Item(Kind.SLIDER, "Толщина обводки", "handWidth", 0.4f),
            new Item(Kind.COLOR, "Цвет шейдера", "handfx", 0),
            new Item(Kind.HEAD, "Основная рука", "", 0),
            new Item(Kind.SLIDER, "Размер", "hand.3", 0.5f),
            new Item(Kind.SLIDER, "X смещение", "hand.0", 0.5f),
            new Item(Kind.SLIDER, "Y смещение", "hand.1", 0.5f),
            new Item(Kind.SLIDER, "Z смещение", "hand.2", 0.5f),
            new Item(Kind.HEAD, "Вторая рука", "", 0),
            new Item(Kind.SLIDER, "Размер", "hand.7", 0.5f),
            new Item(Kind.SLIDER, "X смещение", "hand.4", 0.5f),
            new Item(Kind.SLIDER, "Y смещение", "hand.5", 0.5f),
            new Item(Kind.SLIDER, "Z смещение", "hand.6", 0.5f),
    };

    private boolean open;
    private int picker = -1, x, y, w;
    private float hueNow, satNow, valNow;
    private Item active;

    int height() {
        return ITEMS.length * ROW + 6 + (open ? Settings.PICKER : 0);
    }

    private int color() {
        if (!Config.text("handfx.rgb", "").isEmpty()) return Config.colorOf("handfx");
        return java.awt.Color.HSBtoRGB(Config.num("handHue", Config.hue), 0.6f, 1f);
    }

    private static String chosen(Item item) {
        if (item.key.equals("handAnim")) {
            return Config.flag("handAnim") ? ANIMS[1 + Features.style("handAnim") % 4] : ANIMS[0];
        }
        return HandFx.SHADERS[(int) Config.num("handShader.style", 0) % HandFx.SHADERS.length];
    }

    private static void pick(Item item, int step) {
        if (item.key.equals("handAnim")) {
            int now = Config.flag("handAnim") ? 1 + Features.style("handAnim") % 4 : 0;
            int next = Math.floorMod(now + step, ANIMS.length);
            if ((next > 0) != Config.flag("handAnim")) Config.toggle("handAnim");
            if (next > 0) Config.set("handAnim.style", next - 1);
        } else {
            Config.set("handShader.style", Math.floorMod((int) Config.num("handShader.style", 0) + step, HandFx.SHADERS.length));
        }
        Config.save();
    }

    /** Top of a row; rows under the colour swatch move down while the palette is open. */
    private int top(int i) {
        boolean below = open && i > 13;
        return y + 4 + i * ROW + (below ? Settings.PICKER : 0);
    }

    void render(DrawContext c, int left, int upper, int width) {
        x = left;
        y = upper;
        w = width;
        for (int i = 0; i < ITEMS.length; i++) {
            Item item = ITEMS[i];
            int row = top(i);
            switch (item.kind) {
                case HEAD -> {
                    int half = Draw.width(item.label) / 2 + 5;
                    Draw.round(c, x + 8, row + 5, w / 2f - half - 8, 0.7f, 0, 0x22FFFFFF);
                    Draw.round(c, x + w / 2f + half, row + 5, w / 2f - half - 8, 0.7f, 0, 0x22FFFFFF);
                    Draw.text(c, item.label, x + w / 2 - Draw.width(item.label) / 2, row + 1, Draw.MUTED);
                }
                case CHECK -> {
                    boolean on = Config.flag(item.key);
                    Draw.text(c, item.label, x + 8, row + 1, on ? Draw.WHITE : Draw.MUTED);
                    Draw.round(c, x + w - 18, row + 1, 10, 10, 3, on ? Config.accent() : 0xFF2A2C3A);
                    if (on) {
                        for (int d = 0; d < 3; d++) Draw.round(c, x + w - 16 + d, row + 5 + d, 1.5f, 1.5f, 0.7f, 0xFF0E1018);
                        for (int d = 0; d < 4; d++) Draw.round(c, x + w - 14 + d, row + 7 - d, 1.5f, 1.5f, 0.7f, 0xFF0E1018);
                    }
                }
                case PICK -> {
                    Draw.text(c, item.label, x + 8, row + 1, Draw.MUTED);
                    Draw.round(c, x + 90, row - 0.5f, w - 98, 12, 4, 0x1CFFFFFF);
                    String text = chosen(item);
                    Draw.text(c, "‹", x + 95, row + 1, Draw.MUTED);
                    Draw.text(c, "›", x + w - 16, row + 1, Draw.MUTED);
                    Draw.text(c, text, x + 90 + (w - 98 - Draw.width(text)) / 2, row + 1, Draw.WHITE);
                }
                case SLIDER -> {
                    float v = Config.num(item.key, item.fallback);
                    int track = w - 104;
                    Draw.text(c, item.label, x + 8, row + 1, Draw.MUTED);
                    Draw.round(c, x + 90, row + 5, track, 2, 1, 0xFF2F3242);
                    Draw.round(c, x + 90, row + 5, track * v, 2, 1, Config.accent());
                    Draw.round(c, x + 90 + track * v - 3.5f, row + 2.5f, 7, 7, 3.5f, Config.accent());
                    Draw.round(c, x + 90 + track * v - 2, row + 4, 4, 4, 2, 0xFF12131C);
                }
                case COLOR -> {
                    Draw.text(c, item.label, x + 8, row + 1, Draw.MUTED);
                    Draw.round(c, x + w - 34, row + 1, 26, 10, 3, color() | 0xFF000000);
                }
            }
        }
        if (open) Settings.palette(c, x + 8, top(13) + ROW, w - 16, hueNow, satNow, valNow);
    }

    void click(double mouseX, double mouseY, int button) {
        if (open) {
            int from = top(13) + ROW;
            if (mouseY >= from - 2 && mouseY < from + Settings.PICKER) {
                if (mouseY < from + 10) {
                    int n = (int) Math.floor((mouseX - x - 8) / ((w - 16) / (double) Settings.PRESETS.length));
                    if (n >= 0 && n < Settings.PRESETS.length) {
                        Config.setColor("handfx.rgb", Settings.PRESETS[n]);
                        Config.save();
                        open = false;
                    }
                    return;
                }
                if (mouseY >= from + 12 && mouseY < from + 62) picker = 0;
                else if (mouseY >= from + 64 && mouseY < from + 78) picker = 1;
                if (picker >= 0) drag(mouseX, mouseY);
                return;
            }
        }
        for (int i = 0; i < ITEMS.length; i++) {
            if (mouseY < top(i) - 1 || mouseY >= top(i) + ROW - 1) continue;
            Item item = ITEMS[i];
            switch (item.kind) {
                case CHECK -> Config.toggle(item.key);
                case PICK -> pick(item, mouseX < x + 90 + (w - 98) / 2.0 || button == 1 ? -1 : 1);
                case SLIDER -> {
                    if (button == 0 && mouseX >= x + 84) {
                        active = item;
                        drag(mouseX, mouseY);
                    }
                }
                case COLOR -> {
                    open = !open;
                    int rgb = color();
                    float[] hsb = java.awt.Color.RGBtoHSB(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, null);
                    hueNow = hsb[0];
                    satNow = hsb[1];
                    valNow = hsb[2];
                }
                default -> { }
            }
            return;
        }
    }

    void drag(double mouseX, double mouseY) {
        if (active != null) Config.set(active.key, share((mouseX - x - 90) / (w - 104)));
        if (picker < 0) return;
        float across = share((mouseX - x - 8) / (w - 16));
        if (picker == 1) hueNow = across;
        else {
            satNow = across;
            valNow = 1 - share((mouseY - top(13) - ROW - 12) / 48);
        }
        Config.setColor("handfx.rgb", java.awt.Color.HSBtoRGB(hueNow, satNow, valNow));
    }

    private static float share(double v) {
        return (float) Math.max(0, Math.min(1, v));
    }

    boolean release() {
        if (active == null && picker < 0) return false;
        active = null;
        picker = -1;
        Config.save();
        return true;
    }
}
