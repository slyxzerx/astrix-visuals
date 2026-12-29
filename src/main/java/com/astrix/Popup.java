package com.astrix;

import net.minecraft.client.gui.DrawContext;

/** Right click settings of a HUD panel while the chat is open. */
public final class Popup {
    private static final int W = 204;
    private static Settings settings;
    private static int panel, x, y;

    public static void open(int id, double mouseX, double mouseY, int screenW, int screenH) {
        panel = id;
        settings = new Settings(id);
        x = (int) Math.max(0, Math.min(mouseX, screenW - W));
        y = (int) Math.max(0, Math.min(mouseY, screenH - height()));
    }

    public static void openHand(double mouseX, double mouseY, int screenW, int screenH) {
        for (Features.Feature f : Features.ALL) {
            if (!"hand".equals(f.key())) continue;
            panel = -1;
            settings = new Settings(f);
            x = (int) Math.max(0, Math.min(mouseX, screenW - W));
            y = (int) Math.max(0, Math.min(mouseY, screenH - height()));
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
        c.getMatrices().push();
        c.getMatrices().translate(0f, 0f, 400f);
        Draw.round(c, x, y, W, height(), 9, 0xF8141226);
        Draw.text(c, panel < 0 ? "Custom Hand" : Config.NAMES[panel], x + 8, y + 7, Config.accent());
        settings.render(c, x, y + 20, W);
        c.getMatrices().pop();
    }

    public static boolean key(int keyCode) {
        return settings != null && settings.key(keyCode);
    }

    public static boolean click(double mouseX, double mouseY, int button) {
        if (settings == null) return false;
        if (mouseX < x || mouseX > x + W || mouseY < y || mouseY > y + height()) {
            close();
            return false;
        }
        settings.click(mouseX, mouseY, button);
        return true;
    }

    public static void drag(double mouseX) {
        if (settings != null) settings.drag(mouseX);
    }

    public static boolean release() {
        return settings != null && settings.release();
    }
}
