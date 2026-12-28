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
    /** Last drawn x, y, width, height of each panel; width 0 means hidden. */
    public static final int[][] BOUNDS = new int[4][4];

    public static void render(DrawContext c) {
        MinecraftClient mc = MinecraftClient.getInstance();
        ClientPlayerEntity player = mc.player;
        for (int[] b : BOUNDS) b[2] = 0;
        if (!Config.hud || player == null || mc.options.hudHidden || mc.getDebugHud().shouldShowDebugHud()) return;
        int accent = Config.accent();

        if (Config.on[0]) {
            PlayerListEntry entry = mc.getNetworkHandler() == null ? null
                    : mc.getNetworkHandler().getPlayerListEntry(player.getUuid());
            int ping = entry == null ? 0 : entry.getLatency();
            String brand = "✦ ASTRIX";
            String info = player.getName().getString() + "   " + mc.getCurrentFps() + " fps   " + ping + " ms";
            int brandWidth = Draw.width(brand);
            int[] b = panel(c, 0, brandWidth + Draw.width(info) + 30, 20);
            Draw.text(c, brand, b[0] + 8, b[1] + 5, accent);
            Draw.text(c, info, b[0] + 20 + brandWidth, b[1] + 5, Draw.WHITE);
        }

        if (Config.on[1]) {
            double dx = player.getX() - player.prevX;
            double dz = player.getZ() - player.prevZ;
            String coords = "X " + player.getBlockX() + "   Y " + player.getBlockY() + "   Z " + player.getBlockZ();
            String speed = String.format(Locale.ROOT, "%.1f блок/с", Math.sqrt(dx * dx + dz * dz) * 20);
            int coordsWidth = Draw.width(coords);
            int[] b = panel(c, 1, coordsWidth + Draw.width(speed) + 28, 20);
            Draw.text(c, coords, b[0] + 8, b[1] + 5, Draw.WHITE);
            Draw.text(c, speed, b[0] + 20 + coordsWidth, b[1] + 5, accent);
        }

        if (Config.on[2]) {
            int[] b = panel(c, 2, 140, 46);
            Draw.text(c, "Горячие клавиши", b[0] + 8, b[1] + 6, accent);
            row(c, b[0], b[1] + 19, "HUD", "Y");
            row(c, b[0], b[1] + 31, "Меню", "RSHIFT");
        }

        if (Config.on[3]) {
            List<String[]> rows = new ArrayList<>();
            for (StatusEffectInstance effect : player.getStatusEffects()) {
                int seconds = effect.getDuration() / 20;
                String time = effect.isInfinite() ? "∞" : String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
                String name = effect.getEffectType().value().getName().getString();
                if (effect.getAmplifier() > 0) name += " " + (effect.getAmplifier() + 1);
                rows.add(new String[]{name, time});
            }
            // While chat is open show a sample so the empty panel can be moved
            if (rows.isEmpty() && mc.currentScreen instanceof ChatScreen) rows.add(new String[]{"Пример эффекта", "1:00"});
            if (rows.isEmpty()) return;
            int[] b = panel(c, 3, 140, 22 + rows.size() * 12);
            Draw.text(c, "Эффекты", b[0] + 8, b[1] + 6, accent);
            for (int i = 0; i < rows.size(); i++) row(c, b[0], b[1] + 19 + i * 12, rows.get(i)[0], rows.get(i)[1]);
        }
    }

    private static int[] panel(DrawContext c, int id, int w, int h) {
        int[] b = BOUNDS[id];
        b[0] = Math.round(Config.pos[id][0] * Math.max(0, c.getScaledWindowWidth() - w));
        b[1] = Math.round(Config.pos[id][1] * Math.max(0, c.getScaledWindowHeight() - h));
        b[2] = w;
        b[3] = h;
        Draw.round(c, b[0], b[1], w, h, 6, Config.background());
        return b;
    }

    private static void row(DrawContext c, int x, int y, String left, String right) {
        while (left.length() > 1 && Draw.width(left) > 90) left = left.substring(0, left.length() - 1);
        Draw.text(c, left, x + 8, y, Draw.WHITE);
        Draw.text(c, right, x + 132 - Draw.width(right), y, Draw.MUTED);
    }
}
