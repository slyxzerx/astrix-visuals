package com.astrix;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.entity.effect.StatusEffectInstance;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class Hud {
    /** Last drawn x, y, width, height of each panel on screen; width 0 means hidden. */
    public static final int[][] BOUNDS = new int[Config.COUNT][4];
    public static final String[] BUTTONS = {"<<", "II", ">>", "Vol-", "Vol+"};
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
            for (StatusEffectInstance effect : player.getStatusEffects()) {
                int seconds = effect.getDuration() / 20;
                String time = effect.isInfinite() ? "∞" : String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
                String name = effect.getEffectType().value().getName().getString();
                if (effect.getAmplifier() > 0) name += " " + (effect.getAmplifier() + 1);
                rows.add(new String[]{name, time});
            }
            if (rows.isEmpty() && editing) rows.add(new String[]{"Пример эффекта", "1:00"});
            if (!rows.isEmpty()) {
                open(c, Config.EFFECTS, 140, 22 + rows.size() * 12);
                Draw.text(c, "Эффекты", 8, 6, accent);
                for (int i = 0; i < rows.size(); i++) row(c, 19 + i * 12, rows.get(i)[0], rows.get(i)[1]);
                Draw.end(c);
            }
        }

        if (Config.on[Config.SPOTIFY] && (Spotify.running || editing)) {
            open(c, Config.SPOTIFY, 160, 52);
            Draw.text(c, Spotify.playing ? "Spotify" : "Spotify · пауза", 8, 5, accent);
            for (int i = 0; i < 6; i++) {
                double wave = Math.abs(Math.sin(System.currentTimeMillis() / (110.0 + i * 37) + i));
                float bar = Spotify.playing ? 2 + (float) (wave * 9) : 2;
                Draw.round(c, 128 + i * 4, 14 - bar, 2.5f, bar, 1, accent);
            }
            String song = Spotify.song.isEmpty() ? "Включите музыку в Spotify" : Spotify.song;
            Draw.text(c, Draw.fit(song, 144), 8, 18, Draw.WHITE);
            for (int i = 0; i < BUTTONS.length; i++) {
                String label = i == 1 && !Spotify.playing ? "▶" : BUTTONS[i];
                Draw.round(c, 8 + i * 29, 33, 27, 14, 4, 0x22FFFFFF);
                Draw.text(c, label, 8 + i * 29 + (27 - Draw.width(label)) / 2, 36, Draw.WHITE);
            }
            Draw.end(c);
        }
    }

    /** Returns true if the click landed on a Spotify button. */
    public static boolean clickSpotify(double mouseX, double mouseY) {
        int[] b = BOUNDS[Config.SPOTIFY];
        if (b[2] == 0) return false;
        double x = (mouseX - b[0]) / Config.size[Config.SPOTIFY];
        double y = (mouseY - b[1]) / Config.size[Config.SPOTIFY];
        for (int i = 0; i < BUTTONS.length; i++) {
            if (x >= 8 + i * 29 && x < 35 + i * 29 && y >= 33 && y < 47) {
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
