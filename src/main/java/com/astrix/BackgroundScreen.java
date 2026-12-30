package com.astrix;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

/** Colour of the main menu background, opened from the game options. */
public class BackgroundScreen extends Screen {
    private final Screen parent;
    private float hue = 0.75f, sat = 0.7f, val = 1f;
    private int picker = -1;

    public BackgroundScreen(Screen parent) {
        super(Text.literal("Цвет главного фона"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int rgb = MainMenu.accent();
        float[] hsb = java.awt.Color.RGBtoHSB(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, null);
        hue = hsb[0];
        sat = hsb[1];
        val = hsb[2];
        addDrawableChild(ButtonWidget.builder(Text.literal("Как на картинке"), b -> {
            Config.setText("mainBg.rgb", "");
            Config.save();
        }).dimensions(width / 2 - 110, height / 2 + 56, 106, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Готово"), b -> close())
                .dimensions(width / 2 + 4, height / 2 + 56, 106, 20).build());
    }

    @Override
    public void renderBackground(DrawContext c, int mouseX, int mouseY, float delta) {
        MainMenu.background(c, width, height);
        int x = width / 2 - 130, y = height / 2 - 66;
        Draw.round(c, x, y, 260, 116, 14, 0xD00D0916);
        Draw.text(c, "Цвет главного фона", x + 12, y + 10, Draw.WHITE);
        Settings.palette(c, x + 12, y + 30, 236, hue, sat, val);
    }

    private void paint(double mouseX, double mouseY) {
        float across = (float) Math.max(0, Math.min(1, (mouseX - (width / 2 - 118)) / 236));
        if (picker == 1) hue = across;
        else {
            sat = across;
            val = 1 - (float) Math.max(0, Math.min(1, (mouseY - (height / 2 - 24)) / 48));
        }
        Config.setColor("mainBg.rgb", java.awt.Color.HSBtoRGB(hue, sat, val));
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int x = width / 2 - 118, row = height / 2 - 36;
        if (mouseX >= x && mouseX < x + 236) {
            if (mouseY >= row - 4 && mouseY < row + 10) {
                int n = (int) ((mouseX - x) / (236.0 / Settings.PRESETS.length));
                Config.setColor("mainBg.rgb", Settings.PRESETS[Math.min(n, Settings.PRESETS.length - 1)]);
                clearAndInit();
                Config.save();
                return true;
            }
            if (mouseY >= row + 12 && mouseY < row + 62) picker = 0;
            else if (mouseY >= row + 64 && mouseY < row + 78) picker = 1;
            if (picker >= 0) {
                paint(mouseX, mouseY);
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        if (picker < 0) return super.mouseDragged(mouseX, mouseY, button, deltaX, deltaY);
        paint(mouseX, mouseY);
        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (picker >= 0) Config.save();
        picker = -1;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public void close() {
        client.setScreen(parent);
    }
}
