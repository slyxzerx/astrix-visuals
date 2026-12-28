package com.astrix;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

public class MenuScreen extends Screen {
    private static final int W = 260;
    private static final int H = 176;

    public MenuScreen() {
        super(Text.literal("Astrix"));
    }

    @Override
    public void render(DrawContext c, int mouseX, int mouseY, float delta) {
        super.render(c, mouseX, mouseY, delta);
        int x = (width - W) / 2;
        int y = (height - H) / 2;
        Draw.round(c, x, y, W, H, 10, Draw.BG);
        c.drawText(textRenderer, "✦ ASTRIX", x + 14, y + 12, Config.accent(), false);
        for (int i = 0; i < Config.NAMES.length; i++) {
            int top = y + 30 + i * 28;
            Draw.round(c, x + 10, top, W - 20, 24, 6, 0x14FFFFFF);
            c.drawText(textRenderer, Config.NAMES[i], x + 20, top + 8, Draw.WHITE, false);
            int sx = x + W - 48;
            Draw.round(c, sx, top + 6, 28, 12, 6, Config.on[i] ? Config.accent() : 0xFF3B3853);
            Draw.round(c, sx + (Config.on[i] ? 18 : 2), top + 8, 8, 8, 4, 0xFFFFFFFF);
        }
        c.drawText(textRenderer, "Цвет", x + 14, y + 154, Draw.MUTED, false);
        for (int i = 0; i < Config.COLORS.length; i++) {
            int cx = x + 50 + i * 22;
            if (i == Config.color) Draw.round(c, cx - 2, y + 149, 18, 18, 9, 0xFFFFFFFF);
            Draw.round(c, cx, y + 151, 14, 14, 7, Config.COLORS[i]);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int x = (width - W) / 2;
        int y = (height - H) / 2;
        for (int i = 0; i < Config.NAMES.length; i++) {
            int top = y + 30 + i * 28;
            if (mouseX >= x + 10 && mouseX < x + W - 10 && mouseY >= top && mouseY < top + 24) {
                Config.on[i] = !Config.on[i];
                Config.save();
                return true;
            }
        }
        for (int i = 0; i < Config.COLORS.length; i++) {
            int cx = x + 50 + i * 22;
            if (mouseX >= cx && mouseX < cx + 14 && mouseY >= y + 151 && mouseY < y + 165) {
                Config.color = i;
                Config.save();
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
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
    public boolean shouldPause() {
        return false;
    }
}
