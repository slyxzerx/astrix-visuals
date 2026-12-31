package com.astrix;

import net.minecraft.client.gui.DrawContext;

/** Right click settings of a HUD panel while the chat is open. */
public final class Popup {
    private static final int W = 204;
    /** The window is drawn 1.5 times smaller than its layout. */
    private static float S = 1f / 1.5f;
    private static Settings settings;
    private static int panel, x, y;

    public static void open(int id, double mouseX, double mouseY, int screenW, int screenH) {
        panel = id;
        S = 1f / 1.5f;
        settings = new Settings(id);
        x = (int) Math.max(0, Math.min(mouseX, screenW - W * S));
        y = (int) Math.max(0, Math.min(mouseY, screenH - height() * S));
    }

    public static void openHand(double mouseX, double mouseY, int screenW, int screenH) {
        for (Features.Feature f : Features.ALL) {
            if (!"hand".equals(f.key())) continue;
            panel = -1;
            settings = new Settings(f);
            S = Math.min(1f / 1.5f, (screenH - 24f) / height());
            x = 6;
            y = (int) Math.max(2, (screenH - 16 - height() * S) / 2);
        }
    }

    private static int height() {
        return 22 + settings.height();
    }

    public static void close() {
        if (settings != null) Config.save();
        settings = null;
    }

    public static void render(DrawContext c) {
        if (settings == null) return;
        // Same transparency and blur as the panel itself; the hand window follows the watermark
        int look = panel < 0 ? Config.BRAND : panel;
        c.getMatrices().push();
        c.getMatrices().translate(0f, 0f, 400f);
        Draw.begin(c, x, y, S);
        Config.use(panel < 0 ? "hand" : "p" + panel);
        Draw.rounding(Config.num("round" + look, Config.num("round", 0.5f)));
        Draw.blur(c, 0, 0, W, height(), 9, Config.blur[look]);
        Draw.round(c, 0, 0, W, height(), 9, Config.background(Config.opacity[look]));
        Config.use(panel < 0 ? "hand" : "p" + panel);
        Draw.text(c, panel < 0 ? "Custom Hand" : Config.NAMES[panel], 8, 7, Config.accent());
        settings.render(c, 0, 20, W);
        Draw.end(c);
        c.getMatrices().pop();
    }

    public static boolean key(int keyCode) {
        return settings != null && settings.key(keyCode);
    }

    public static boolean click(double mouseX, double mouseY, int button) {
        if (settings == null) return false;
        if (mouseX < x || mouseX > x + W * S || mouseY < y || mouseY > y + height() * S) {
            close();
            return false;
        }
        settings.click((mouseX - x) / S, (mouseY - y) / S, button);
        return true;
    }

    public static void drag(double mouseX, double mouseY) {
        if (settings != null) settings.drag((mouseX - x) / S, (mouseY - y) / S);
    }

    public static boolean release() {
        return settings != null && settings.release();
    }
}
