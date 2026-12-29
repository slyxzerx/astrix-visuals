package com.astrix;

import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.gui.screen.ChatScreen;

/** While chat is open: grid, dragging, right click settings and Spotify buttons. */
public final class ChatEditor {
    private static final int GRID = 5;
    private static int dragging = -1;
    private static float slide;
    private static double grabX, grabY;

    public static void register() {
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (!(screen instanceof ChatScreen)) return;
            dragging = -1;

            ScreenEvents.beforeRender(screen).register((s, c, mouseX, mouseY, delta) -> {
                c.fill(0, 0, s.width, s.height, 0x40000000);
                if (Config.grid) {
                    int rgb = Config.accent() & 0xFFFFFF;
                    for (int x = 0; x < s.width; x += GRID) c.fill(x, 0, x + 1, s.height, 0x14000000 | rgb);
                    for (int y = 0; y < s.height; y += GRID) c.fill(0, y, s.width, y + 1, 0x14000000 | rgb);
                    c.fill(s.width / 2, 0, s.width / 2 + 1, s.height, 0x80000000 | rgb);
                    c.fill(0, s.height / 2, s.width, s.height / 2 + 1, 0x80000000 | rgb);
                }
                if (dragging >= 0) move(s.width, s.height, mouseX, mouseY);
                Popup.drag(mouseX);
            });
            ScreenEvents.afterRender(screen).register((s, c, mouseX, mouseY, delta) -> {
                slide += ((Config.grid ? 0f : 1f) - slide) * Math.min(1f, delta * 0.45f);
                Draw.round(c, 4, 4, 120, 18, 9, 0xEE0E0D1A);
                Draw.round(c, 6 + slide * 58, 6, 58, 14, 7, Config.accent());
                label(c, 6, "Сетка вкл", Config.grid);
                label(c, 64, "Сетка выкл", !Config.grid);
                Popup.render(c);
            });

            ScreenMouseEvents.allowMouseClick(screen).register((s, mouseX, mouseY, button) -> {
                if (Popup.click(mouseX, mouseY, button)) return false;
                if (button == 0 && mouseY >= 4 && mouseY < 22 && mouseX >= 4 && mouseX < 124) {
                    Config.grid = mouseX < 64;
                    Config.save();
                    return false;
                }
                if (button == 0 && Hud.clickSpotify(mouseX, mouseY)) return false;
                for (int i = 0; i < Config.COUNT; i++) {
                    int[] b = Hud.BOUNDS[i];
                    if (!Config.on[i] || b[2] == 0 || !Config.hud || mouseX < b[0] || mouseX >= b[0] + b[2]
                            || mouseY < b[1] || mouseY >= b[1] + b[3]) continue;
                    if (button == 1) {
                        Popup.open(i, mouseX, mouseY, s.width, s.height);
                        return false;
                    }
                    if (button == 0 && i != Config.HOTBAR) {
                        dragging = i;
                        grabX = mouseX - b[0];
                        grabY = mouseY - b[1];
                        return false;
                    }
                }
                return true;
            });
            ScreenMouseEvents.allowMouseRelease(screen).register((s, mouseX, mouseY, button) -> {
                if (Popup.release()) return false;
                if (dragging < 0) return true;
                dragging = -1;
                Config.save();
                return false;
            });
            ScreenEvents.remove(screen).register(s -> {
                if (dragging >= 0) Config.save();
                dragging = -1;
                Popup.close();
            });
        });
    }

    private static void label(net.minecraft.client.gui.DrawContext c, int x, String text, boolean selected) {
        Draw.text(c, text, x + (58 - Draw.width(text)) / 2, 8, selected ? 0xFF100C24 : Draw.WHITE);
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
