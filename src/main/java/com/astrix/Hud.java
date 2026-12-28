package com.astrix;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.entity.effect.StatusEffectInstance;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class Hud {
    /** Last drawn x, y, width, height of each panel on screen; width 0 means hidden. */
    public static final int[][] BOUNDS = new int[Config.COUNT][4];
    public static final String[] BUTTONS = {"«", "II", "»", "−", "+"};
    private static final int[] KEYS = {Spotify.PREVIOUS, Spotify.PLAY, Spotify.NEXT, Spotify.QUIETER, Spotify.LOUDER};

    public static void render(DrawContext c) {
        MinecraftClient mc = MinecraftClient.getInstance();
        ClientPlayerEntity player = mc.player;
        for (int i = 0; i < Config.HOTBAR; i++) BOUNDS[i][2] = 0;
        if (!Config.hud || player == null || mc.options.hudHidden || mc.getDebugHud().shouldShowDebugHud()) return;
        int accent = Config.accent();
        boolean editing = mc.currentScreen instanceof ChatScreen;

        if (Config.on[Config.BRAND]) {
            PlayerListEntry entry = mc.getNetworkHandler() == null ? null
                    : mc.getNetworkHandler().getPlayerListEntry(player.getUuid());
            int ping = entry == null ? 0 : entry.getLatency();
            String info = player.getName().getString() + "   " + mc.getCurrentFps() + " fps   " + ping + " ms";
            int brand = Draw.width("Astrix");
            int w = 28 + brand + 14 + Draw.width(info) + 10;
            open(c, Config.BRAND, w, 22);
            Images.logo(c, 7, 2, 18, Config.size[Config.BRAND]);
            Draw.text(c, "Astrix", 28, 6, accent);
            Draw.text(c, info, 28 + brand + 14, 6, Draw.WHITE);
            Draw.end(c);
        }

        if (Config.on[Config.COORDS]) {
            double dx = player.getX() - player.prevX;
            double dz = player.getZ() - player.prevZ;
            String coords = "X " + player.getBlockX() + "   Y " + player.getBlockY() + "   Z " + player.getBlockZ();
            String speed = String.format(Locale.ROOT, "%.1f блок/с", Math.sqrt(dx * dx + dz * dz) * 20);
            int cw = Draw.width(coords);
            open(c, Config.COORDS, cw + Draw.width(speed) + 28, 20);
            Draw.text(c, coords, 8, 5, Draw.WHITE);
            Draw.text(c, speed, 20 + cw, 5, accent);
            Draw.end(c);
        }

        if (Config.on[Config.KEYS]) {
            open(c, Config.KEYS, 140, 46);
            Draw.text(c, "Горячие клавиши", 8, 6, accent);
            row(c, 19, "HUD", "Y");
            row(c, 31, "Меню", "RSHIFT");
            Draw.end(c);
        }

        if (Config.on[Config.EFFECTS]) {
            List<String[]> rows = new ArrayList<>();
            List<StatusEffectInstance> effects = new ArrayList<>();
            for (StatusEffectInstance effect : player.getStatusEffects()) {
                if (!effect.shouldShowIcon()) continue;
                effects.add(effect);
                int seconds = effect.getDuration() / 20;
                String time = effect.isInfinite() ? "∞" : String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
                String name = effect.getEffectType().value().getName().getString();
                if (effect.getAmplifier() > 0) name += " " + (effect.getAmplifier() + 1);
                rows.add(new String[]{name, time});
            }
            if (rows.isEmpty() && editing) rows.add(new String[]{"Пример эффекта", "1:00"});
            if (!rows.isEmpty()) {
                open(c, Config.EFFECTS, 150, 22 + rows.size() * 18);
                Draw.text(c, "Эффекты", 8, 6, accent);
                for (int i = 0; i < rows.size(); i++) {
                    int y = 19 + i * 18;
                    Draw.round(c, 6, y, 16, 16, 5, 0x22FFFFFF);
                    if (i < effects.size()) {
                        c.drawSpriteStretched(RenderLayer::getGuiTextured,
                                mc.getStatusEffectSpriteManager().getSprite(effects.get(i).getEffectType()), 7, y + 1, 14, 14);
                    }
                    Draw.text(c, Draw.fit(rows.get(i)[0], 80), 27, y + 4, Draw.WHITE);
                    Draw.text(c, rows.get(i)[1], 142 - Draw.width(rows.get(i)[1]), y + 4, Draw.MUTED);
                }
                Draw.end(c);
            }
        }

        if (Config.on[Config.SPOTIFY] && (Spotify.running || editing)) {
            open(c, Config.SPOTIFY, 190, 68);
            Draw.round(c, 6, 6, 42, 42, 8, 0x33FFFFFF);
            if (Spotify.art.isEmpty()) Images.logo(c, 12, 12, 30, Config.size[Config.SPOTIFY]);
            else Images.art(c, Spotify.art, 7, 7, 40, Config.size[Config.SPOTIFY]);
            String song = Spotify.song.isEmpty() ? "Включите музыку" : Spotify.song;
            Draw.text(c, Draw.fit(song, 106), 54, 8, Draw.WHITE);
            for (int i = 0; i < 6; i++) {
                double wave = Math.abs(Math.sin(System.currentTimeMillis() / (110.0 + i * 37) + i));
                float bar = Spotify.playing ? 2 + (float) (wave * 9) : 2;
                Draw.round(c, 164 + i * 3.5f, 17 - bar, 2.5f, bar, 1, accent);
            }
            for (int i = 0; i < BUTTONS.length; i++) {
                String label = i == 1 && !Spotify.playing ? "▶" : BUTTONS[i];
                int bx = 54 + i * 26;
                Draw.round(c, bx, 24, 22, 22, 11, i == 1 ? accent : 0x2AFFFFFF);
                Draw.text(c, label, bx + (22 - Draw.width(label)) / 2, 30, i == 1 ? 0xFF100C24 : Draw.WHITE);
            }
            float done = Spotify.progress();
            Draw.round(c, 8, 54, 174, 3, 1.5f, 0x33FFFFFF);
            if (done > 0) Draw.round(c, 8, 54, 174 * done, 3, 1.5f, accent);
            Draw.round(c, 8 + 174 * done - 3, 52.5f, 6, 6, 3, Draw.WHITE);
            Draw.text(c, Spotify.clock(done), 8, 58, Draw.MUTED);
            Draw.text(c, Spotify.clock(1f), 182 - Draw.width(Spotify.clock(1f)), 58, Draw.MUTED);
            Draw.end(c);
        }
    }

    /** Returns true if the click landed on a Spotify button or the progress bar. */
    public static boolean clickSpotify(double mouseX, double mouseY) {
        int[] b = BOUNDS[Config.SPOTIFY];
        if (b[2] == 0) return false;
        double x = (mouseX - b[0]) / Config.size[Config.SPOTIFY];
        double y = (mouseY - b[1]) / Config.size[Config.SPOTIFY];
        if (x >= 8 && x <= 182 && y >= 50 && y < 60) {
            Spotify.seek((float) ((x - 8) / 174));
            return true;
        }
        for (int i = 0; i < BUTTONS.length; i++) {
            if (x >= 54 + i * 26 && x < 76 + i * 26 && y >= 24 && y < 46) {
                Spotify.press(KEYS[i]);
                return true;
            }
        }
        return false;
    }

    /** Places a panel, draws its blurred background and moves drawing into its own coordinates. */
    private static void open(DrawContext c, int id, int w, int h) {
        float k = Config.size[id];
        int[] b = BOUNDS[id];
        b[2] = Math.round(w * k);
        b[3] = Math.round(h * k);
        b[0] = Math.round(Config.pos[id][0] * Math.max(0, c.getScaledWindowWidth() - b[2]));
        b[1] = Math.round(Config.pos[id][1] * Math.max(0, c.getScaledWindowHeight() - b[3]));
        Draw.begin(c, b[0], b[1], k);
        Draw.blur(c, 0, 0, w, h, 6, Config.blur[id]);
        Draw.round(c, 0, 0, w, h, 6, Config.background(Config.opacity[id]));
    }

    private static void row(DrawContext c, int y, String left, String right) {
        Draw.text(c, Draw.fit(left, 90), 8, y, Draw.WHITE);
        Draw.text(c, right, 132 - Draw.width(right), y, Draw.MUTED);
    }
}
