package com.astrix;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.entity.effect.StatusEffectInstance;

import java.util.Locale;

public final class Hud {
    public static void render(DrawContext c) {
        MinecraftClient mc = MinecraftClient.getInstance();
        ClientPlayerEntity player = mc.player;
        if (!Config.hud || player == null || mc.options.hudHidden || mc.getDebugHud().shouldShowDebugHud()) return;
        TextRenderer font = mc.textRenderer;
        int width = c.getScaledWindowWidth();
        int height = c.getScaledWindowHeight();
        int accent = Config.accent();

        if (Config.on[0]) {
            PlayerListEntry entry = mc.getNetworkHandler() == null ? null
                    : mc.getNetworkHandler().getPlayerListEntry(player.getUuid());
            int ping = entry == null ? 0 : entry.getLatency();
            String brand = "✦ ASTRIX";
            String info = player.getName().getString() + "   " + mc.getCurrentFps() + " fps   " + ping + " ms";
            int brandWidth = font.getWidth(brand);
            Draw.round(c, 6, 6, brandWidth + font.getWidth(info) + 30, 20, 6, Draw.BG);
            c.drawText(font, brand, 14, 12, accent, false);
            c.drawText(font, info, 24 + brandWidth, 12, Draw.WHITE, false);
        }

        if (Config.on[1]) {
            double dx = player.getX() - player.prevX;
            double dz = player.getZ() - player.prevZ;
            String coords = "X " + player.getBlockX() + "   Y " + player.getBlockY() + "   Z " + player.getBlockZ();
            String speed = String.format(Locale.ROOT, "%.1f блок/с", Math.sqrt(dx * dx + dz * dz) * 20);
            int coordsWidth = font.getWidth(coords);
            Draw.round(c, 6, height - 26, coordsWidth + font.getWidth(speed) + 28, 20, 6, Draw.BG);
            c.drawText(font, coords, 14, height - 20, Draw.WHITE, false);
            c.drawText(font, speed, 26 + coordsWidth, height - 20, accent, false);
        }

        int x = width - 146;
        int y = 6;
        if (Config.on[2]) {
            Draw.round(c, x, y, 140, 46, 6, Draw.BG);
            c.drawText(font, "Горячие клавиши", x + 8, y + 7, accent, false);
            row(c, font, x, y + 20, "HUD", "Y");
            row(c, font, x, y + 32, "Меню", "RSHIFT");
            y += 52;
        }

        if (Config.on[3] && !player.getStatusEffects().isEmpty()) {
            Draw.round(c, x, y, 140, 22 + player.getStatusEffects().size() * 12, 6, Draw.BG);
            c.drawText(font, "Эффекты", x + 8, y + 7, accent, false);
            int line = y + 20;
            for (StatusEffectInstance effect : player.getStatusEffects()) {
                int seconds = effect.getDuration() / 20;
                String time = effect.isInfinite() ? "∞" : String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
                String name = effect.getEffectType().value().getName().getString();
                if (effect.getAmplifier() > 0) name += " " + (effect.getAmplifier() + 1);
                row(c, font, x, line, font.trimToWidth(name, 90), time);
                line += 12;
            }
        }
    }

    private static void row(DrawContext c, TextRenderer font, int x, int y, String left, String right) {
        c.drawText(font, left, x + 8, y, Draw.WHITE, false);
        c.drawText(font, right, x + 132 - font.getWidth(right), y, Draw.MUTED, false);
    }
}
