package com.astrix;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

public class MenuScreen extends Screen {
    private static final int W = 260;
    private static final int H = 224;
    private static final String[] SLIDERS = {"Цвет", "Прозрачность", "Размытие"};
    private static final int TRACK_X = 100;
    private static final int TRACK_W = 140;
    private int active = -1;

    public MenuScreen() {
        super(Text.literal("Astrix"));
    }

    @Override
    public void render(DrawContext c, int mouseX, int mouseY, float delta) {
        // Use our blur strength for this screen only, then restore the player's setting
        var option = client.options.getMenuBackgroundBlurriness();
        int previous = option.getValue();
        option.setValue(Math.round(Config.blur * 10));
        super.render(c, mouseX, mouseY, delta);
        option.setValue(previous);

        int x = (width - W) / 2;
        int y = (height - H) / 2;
        Draw.round(c, x, y, W, H, 10, Config.background());
        Draw.text(c, "✦ ASTRIX", x + 14, y + 11, Config.accent());
        for (int i = 0; i < Config.NAMES.length; i++) {
            int top = y + 28 + i * 27;
            Draw.round(c, x + 10, top, W - 20, 23, 6, 0x14FFFFFF);
            Draw.text(c, Config.NAMES[i], x + 20, top + 7, Draw.WHITE);
            int sx = x + W - 48;
            Draw.round(c, sx, top + 5.5f, 28, 12, 6, Config.on[i] ? Config.accent() : 0xFF3B3853);
            Draw.round(c, sx + (Config.on[i] ? 18 : 2), top + 7.5f, 8, 8, 4, 0xFFFFFFFF);
        }
        for (int i = 0; i < SLIDERS.length; i++) {
            int sy = y + 140 + i * 20;
            Draw.text(c, SLIDERS[i], x + 14, sy, Draw.MUTED);
            int tx = x + TRACK_X;
            if (i == 0) {
                for (int p = 0; p < TRACK_W; p++) {
                    int color = java.awt.Color.HSBtoRGB(p / (float) TRACK_W, 0.45f, 1.0f) | 0xFF000000;
                    c.fill(tx + p, sy + 2, tx + p + 1, sy + 6, color);
                }
            } else {
                Draw.round(c, tx, sy + 2, TRACK_W, 4, 2, 0xFF3B3853);
                if (value(i) > 0) Draw.round(c, tx, sy + 2, TRACK_W * value(i), 4, 2, Config.accent());
            }
            Draw.round(c, tx + TRACK_W * value(i) - 5, sy - 1, 10, 10, 5, 0xFFFFFFFF);
        }
        Draw.round(c, x + 10, y + 198, W - 20, 18, 6, 0x14FFFFFF);
        Draw.text(c, "Сбросить расположение", x + (W - Draw.width("Сбросить расположение")) / 2, y + 203, Draw.WHITE);
    }

    private float value(int slider) {
        return slider == 0 ? Config.hue : slider == 1 ? Config.opacity : Config.blur;
    }

    private void slide(double mouseX) {
        float v = (float) Math.max(0, Math.min(1, (mouseX - (width - W) / 2 - TRACK_X) / TRACK_W));
        if (active == 0) Config.hue = v;
        if (active == 1) Config.opacity = v;
        if (active == 2) Config.blur = v;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) return super.mouseClicked(mouseX, mouseY, button);
        int x = (width - W) / 2;
        int y = (height - H) / 2;
        for (int i = 0; i < Config.NAMES.length; i++) {
            int top = y + 28 + i * 27;
            if (mouseX >= x + 10 && mouseX < x + W - 10 && mouseY >= top && mouseY < top + 23) {
                Config.on[i] = !Config.on[i];
                Config.save();
                return true;
            }
        }
        for (int i = 0; i < SLIDERS.length; i++) {
            int sy = y + 140 + i * 20;
            if (mouseX >= x + TRACK_X - 5 && mouseX <= x + TRACK_X + TRACK_W + 5 && mouseY >= sy - 4 && mouseY < sy + 12) {
                active = i;
                slide(mouseX);
                return true;
            }
        }
        if (mouseX >= x + 10 && mouseX < x + W - 10 && mouseY >= y + 198 && mouseY < y + 216) {
            Config.pos = Config.defaults();
            Config.save();
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        if (active < 0) return super.mouseDragged(mouseX, mouseY, button, deltaX, deltaY);
        slide(mouseX);
        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (active < 0) return super.mouseReleased(mouseX, mouseY, button);
        active = -1;
        Config.save();
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_RIGHT_SHIFT) {
            close();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void removed() {
        Config.save();
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
