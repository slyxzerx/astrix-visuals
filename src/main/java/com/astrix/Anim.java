package com.astrix;

import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.option.Perspective;
import net.minecraft.util.Util;

/** Opening animations for chat, inventory, the ESC menu and the F5 camera. */
public final class Anim {
    private static Perspective perspective;
    private static long switched;

    public static float ease(long since, int millis) {
        float t = Math.min(1f, (Util.getMeasuringTimeMs() - since) / (float) millis);
        return 1f - (1f - t) * (1f - t) * (1f - t);
    }

    public static float camera() {

        Perspective now = MinecraftClient.getInstance().options.getPerspective();
        if (now != perspective) {
            perspective = now;
            switched = Util.getMeasuringTimeMs();
        }
        return Config.flag("animF5") ? 0.15f + 0.85f * ease(switched, 350) : 1f;
    }

    public static void register() {
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            String key = screen instanceof ChatScreen ? "animChat"
                    : screen instanceof HandledScreen<?> ? "animInventory"
                    : screen instanceof GameMenuScreen ? "animEsc" : null;
            if (key == null) return;
            long opened = Util.getMeasuringTimeMs();
            ScreenEvents.beforeRender(screen).register((s, c, mouseX, mouseY, delta) -> {
                c.getMatrices().push();
                if (Config.flag(key)) c.getMatrices().translate(0f, (1f - ease(opened, 220)) * 30f, 0f);
            });
            ScreenEvents.afterRender(screen).register((s, c, mouseX, mouseY, delta) -> c.getMatrices().pop());
        });
    }
}
