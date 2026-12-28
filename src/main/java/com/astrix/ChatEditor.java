package com.astrix;

import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.gui.screen.ChatScreen;

/** While chat is open: shows a grid and lets the panels be dragged. */
public final class ChatEditor {
    private static final int GRID = 10;
    private static int dragging = -1;
    private static double grabX;
    private static double grabY;

    public static void register() {
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (!(screen instanceof ChatScreen)) return;
            dragging = -1;

            ScreenEvents.beforeRender(screen).register((s, c, mouseX, mouseY, delta) -> {
                for (int x = 0; x < s.width; x += GRID) c.fill(x, 0, x + 1, s.height, 0x18FFFFFF);
                for (int y = 0; y < s.height; y += GRID) c.fill(0, y, s.width, y + 1, 0x18FFFFFF);
                c.fill(s.width / 2, 0, s.width / 2 + 1, s.height, 0x60FFFFFF);
                c.fill(0, s.height / 2, s.width, s.height / 2 + 1, 0x60FFFFFF);
                if (dragging >= 0) move(s.width, s.height, mouseX, mouseY);
            });
            ScreenMouseEvents.allowMouseClick(screen).register((s, mouseX, mouseY, button) -> {
                if (button != 0) return true;
                for (int i = 0; i < Hud.BOUNDS.length; i++) {
                    int[] b = Hud.BOUNDS[i];
                    if (b[2] > 0 && mouseX >= b[0] && mouseX < b[0] + b[2] && mouseY >= b[1] && mouseY < b[1] + b[3]) {
                        dragging = i;
                        grabX = mouseX - b[0];
                        grabY = mouseY - b[1];
                        return false;
                    }
                }
                return true;
            });
            ScreenMouseEvents.allowMouseRelease(screen).register((s, mouseX, mouseY, button) -> {
                if (dragging < 0) return true;
                dragging = -1;
                Config.save();
                return false;
            });
            ScreenEvents.remove(screen).register(s -> {
                if (dragging >= 0) Config.save();
                dragging = -1;
            });
        });
    }

    private static void move(int width, int height, double mouseX, double mouseY) {
        int[] b = Hud.BOUNDS[dragging];
        if (b[2] == 0) return;
        Config.pos[dragging][0] = share(mouseX - grabX, width - b[2]);
        Config.pos[dragging][1] = share(mouseY - grabY, height - b[3]);
    }

    private static float share(double wanted, int free) {
        if (free <= 0) return 0f;
        double snapped = Math.round(wanted / GRID) * GRID;
        if (snapped > free - GRID) snapped = free;
        return (float) Math.max(0, Math.min(1, snapped / free));
    }
}
