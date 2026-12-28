package com.astrix;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;

/** Changes time and rain only on this computer; the server is not affected. */
public final class World {
    private static ClientWorld rained;
    private static float before;

    public static void tick(MinecraftClient client) {
        ClientWorld world = client.world;
        if (world == null) return;
        if (Config.customTime) world.getLevelProperties().setTimeOfDay((long) (Config.time * 23999));
        if (Config.customRain) {
            if (rained != world) {
                rained = world;
                before = world.getRainGradient(1f);
            }
            world.setRainGradient(Config.rain);
        } else if (rained == world) {
            world.setRainGradient(before);
            rained = null;
        }
    }
}
