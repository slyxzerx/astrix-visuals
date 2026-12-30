package com.astrix;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.glfw.GLFW;

/** While Left Alt is held the mouse turns only the camera, not the player. */
public final class FreeLook {
    public static boolean active;
    public static float yaw, pitch;
    private static Perspective before;

    static void tick(MinecraftClient mc) {
        boolean held = mc.player != null && mc.currentScreen == null
                && InputUtil.isKeyPressed(mc.getWindow().getHandle(), GLFW.GLFW_KEY_LEFT_ALT);
        if (held == active) return;
        active = held;
        if (held) {
            yaw = mc.player.getYaw();
            pitch = mc.player.getPitch();
            before = mc.options.getPerspective();
            mc.options.setPerspective(Perspective.THIRD_PERSON_BACK);
        } else {
            mc.options.setPerspective(before);
        }
    }

    public static void turn(double dx, double dy) {
        yaw += (float) dx * 0.15f;
        pitch = MathHelper.clamp(pitch + (float) dy * 0.15f, -90f, 90f);
    }
}
