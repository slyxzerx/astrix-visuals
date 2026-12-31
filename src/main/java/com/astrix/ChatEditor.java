package com.astrix;

import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;

/** Chat stays normal until a panel is clicked; then the grid and dimming appear. */
public final class ChatEditor {
    private static final int GRID = 5, SW = 62, SH = 10;
    private static int dragging = -1;
    private static double grabX, grabY;
    private static boolean editing;
    private static float slide;

    /** Top left corner of the small grid switch; the corner is chosen with a right click on it. */
    private static int[] corner(int width, int height) {
        int at = (int) Config.num("gridCorner", 0);
        int x = at == 1 || at == 2 ? width - SW - 4 : 4;
        int y = at >= 2 ? height - SH - 30 : 4;
        return new int[]{x, y};
    }

    public static void register() {
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (!(screen instanceof ChatScreen)) return;
            dragging = -1;
            editing = false;

            ScreenEvents.beforeRender(screen).register((s, c, mouseX, mouseY, delta) -> {
                if (editing) {
                    c.fill(0, 0, s.width, s.height, 0x40000000);
                    if (Config.grid) grid(c, s.width, s.height);
                }
                if (dragging >= 0) move(s.width, s.height, mouseX, mouseY);
                Popup.drag(mouseX, mouseY);
                HandFx.drag(mouseX, mouseY, s.height);
            });
            ScreenEvents.afterRender(screen).register((s, c, mouseX, mouseY, delta) -> {
                toggle(c, s.width, s.height, delta);
                labels(c);
                Popup.render(c);
            });
            ScreenKeyboardEvents.allowKeyPress(screen).register((s, key, scancode, modifiers) -> !Popup.key(key));

            ScreenMouseEvents.allowMouseClick(screen).register((s, mouseX, mouseY, button) -> {
                if (Popup.click(mouseX, mouseY, button)) return false;
                int[] at = corner(s.width, s.height);
                if (mouseX >= at[0] && mouseX < at[0] + SW && mouseY >= at[1] && mouseY < at[1] + SH) {
                    if (button == 1) Config.set("gridCorner", ((int) Config.num("gridCorner", 0) + 1) % 4);
                    else Config.grid = mouseX < at[0] + SW / 2.0;
                    Config.save();
                    return false;
                }
                if (button == 0 && (Hud.clickSpotify(mouseX, mouseY) || Hud.clickMusic(mouseX, mouseY))) return false;
                // The cross next to a panel's name switches the panel off
                for (int i = 0; i < Config.COUNT && button == 0; i++) {
                    int[] cross = cross(i);
                    if (cross == null || mouseX < cross[0] || mouseX >= cross[0] + 9 || mouseY < cross[1] || mouseY >= cross[1] + 9) continue;
                    Config.on[i] = false;
                    Config.save();
                    return false;
                }
                for (int i = 0; i < Config.COUNT; i++) {
                    int[] b = Hud.BOUNDS[i];
                    if (!Config.hud || !Config.on[i] || b[2] == 0 || mouseX < b[0] || mouseX >= b[0] + b[2]
                            || mouseY < b[1] || mouseY >= b[1] + b[3]) continue;
                    editing = true;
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
                // The item in hand: left button drags it, right button opens its settings
                if (mouseY < s.height - 16 && Config.flag("hand") && HandFx.hover != 0) {
                    if (button == 1) Popup.openHand(mouseX, mouseY, s.width, s.height);
                    else if (button == 0) HandFx.startDrag(mouseX, mouseY);
                    return false;
                }
                return true;
            });
            ScreenMouseEvents.allowMouseRelease(screen).register((s, mouseX, mouseY, button) -> {
                if (Popup.release() || HandFx.stopDrag()) return false;
                if (dragging < 0) return true;
                dragging = -1;
                Config.save();
                return false;
            });
            ScreenEvents.remove(screen).register(s -> {
                if (dragging >= 0) Config.save();
                dragging = -1;
                editing = false;
                HandFx.stopDrag();
                Popup.close();
            });
        });
    }

    /** Where the cross of a panel's label sits, or null when the panel has no label. */
    private static int[] cross(int i) {
        int[] b = Hud.BOUNDS[i];
        if (!Config.hud || !Config.on[i] || i == Config.HOTBAR || b[2] == 0 || b[1] < 10) return null;
        int wide = Math.max(b[2], (int) (Draw.width(Config.NAMES[i]) * 0.7f) + 16);
        return new int[]{b[0] + wide - 9, b[1] - 10};
    }

    private static void labels(DrawContext c) {
        for (int i = 0; i < Config.COUNT; i++) {
            int[] at = cross(i);
            if (at == null) continue;
            Draw.begin(c, Hud.BOUNDS[i][0] + 2, at[1] + 2, 0.7f);
            Draw.round(c, 0, 1, 6, 6, 3, Draw.MUTED);
            Draw.text(c, Config.NAMES[i], 9, 0, Draw.MUTED);
            Draw.end(c);
            Draw.begin(c, at[0], at[1], 0.7f);
            Draw.text(c, "×", 3, 2, Draw.MUTED);
            Draw.end(c);
        }
    }

    private static void grid(DrawContext c, int width, int height) {
        int rgb = Config.accent() & 0xFFFFFF;
        for (int x = 0; x < width; x += GRID) c.fill(x, 0, x + 1, height, 0x14000000 | rgb);
        for (int y = 0; y < height; y += GRID) c.fill(0, y, width, y + 1, 0x14000000 | rgb);
        c.fill(width / 2, 0, width / 2 + 1, height, 0x80000000 | rgb);
        c.fill(0, height / 2, width, height / 2 + 1, 0x80000000 | rgb);
    }

    private static void toggle(DrawContext c, int width, int height, float delta) {
        int[] at = corner(width, height);
        slide += ((Config.grid ? 0f : 1f) - slide) * Math.min(1f, delta * 0.45f);
        Draw.begin(c, at[0], at[1], 0.5f);
        Draw.round(c, 0, 0, 124, 20, 10, 0xEE0E0D1A);
        Draw.round(c, 2 + slide * 60, 2, 60, 16, 8, Config.accent());
        Draw.text(c, "Сетка", 32 - Draw.width("Сетка") / 2, 6, Config.grid ? 0xFF100C24 : Draw.WHITE);
        Draw.text(c, "Свободно", 92 - Draw.width("Свободно") / 2, 6, Config.grid ? Draw.WHITE : 0xFF100C24);
        Draw.end(c);
    }

    private static void move(int width, int height, double mouseX, double mouseY) {
        int[] b = Hud.BOUNDS[dragging];
        if (b[2] == 0) return;
        Config.pos[dragging][0] = share(mouseX - grabX, width - b[2]);
        Config.pos[dragging][1] = share(mouseY - grabY, height - b[3]);
    }

    private static float share(double wanted, int free) {
        if (free <= 0) return 0f;
        double snapped = Config.grid ? Math.round(wanted / GRID) * GRID : wanted;
        if (snapped > free - GRID) snapped = free;
        return (float) Math.max(0, Math.min(1, snapped / free));
    }
}
