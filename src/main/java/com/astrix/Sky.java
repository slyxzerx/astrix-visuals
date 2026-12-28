package com.astrix;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.world.World;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.Random;

/** Space skies drawn far behind the terrain, so blocks still cover them. */
public final class Sky {
    public static final String[] NAMES = {"Обычное", "Космос", "Солнечная система", "Чёрная дыра"};
    private static final float[][] STARS = new float[900][4];
    private static float distance;

    public static void register() {
        Random random = new Random(7);
        for (float[] s : STARS) {
            Vector3f d = new Vector3f((float) random.nextGaussian(), (float) random.nextGaussian(), (float) random.nextGaussian()).normalize();
            s[0] = d.x;
            s[1] = d.y;
            s[2] = d.z;
            s[3] = random.nextFloat();
        }
        WorldRenderEvents.AFTER_ENTITIES.register(Sky::render);
    }

    private static void render(WorldRenderContext context) {
        int mode = (int) Config.num("sky", 0);
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mode == 0 || context.consumers() == null || context.matrixStack() == null
                || mc.world == null || mc.world.getRegistryKey() != World.OVERWORLD) return;
        // Beyond the loaded terrain but inside the far clipping plane
        distance = mc.options.getClampedViewDistance() * 16f * 2.2f;
        VertexConsumer v = context.consumers().getBuffer(RenderLayer.getDebugQuads());
        Matrix4f m = context.matrixStack().peek().getPositionMatrix();
        double time = System.currentTimeMillis() / 1000.0;

        dome(v, m);
        for (float[] s : STARS) {
            int alpha = (int) (130 + 120 * Math.abs(Math.sin(time * (0.4 + s[3]) + s[3] * 30)));
            disc(v, m, new Vector3f(s[0], s[1], s[2]), 0.0016f + s[3] * 0.0022f, (alpha << 24) | 0xFFFFFF, 6, 0.96f);
        }
        int accent = Config.accent() & 0xFFFFFF;
        for (int i = 0; i < 14; i++) {
            float[] s = STARS[i * 37];
            disc(v, m, new Vector3f(s[0], Math.abs(s[1]), s[2]).normalize(), 0.18f + s[3] * 0.2f, 0x16000000 | accent, 24, 0.97f);
        }

        if (mode == 2) {
            Vector3f sun = new Vector3f(0.2f, 0.75f, -0.62f).normalize();
            disc(v, m, sun, 0.17f, 0x30FFB347, 40, 0.94f);
            disc(v, m, sun, 0.09f, 0xFFFFD36B, 40, 0.93f);
            int[] colors = {0xFFB0A59A, 0xFFE8C07A, 0xFF4C8DFF, 0xFFD9603B, 0xFFD9B48F, 0xFFE6D3A3, 0xFF8FE0E0, 0xFF5B74E0};
            Vector3f side = new Vector3f(sun).cross(0, 1, 0).normalize();
            Vector3f up = new Vector3f(side).cross(sun).normalize();
            for (int i = 0; i < colors.length; i++) {
                double angle = time * 0.25 / (i + 1) + i * 2.1;
                float orbit = 0.18f + i * 0.085f;
                Vector3f p = new Vector3f(sun)
                        .add(new Vector3f(side).mul((float) Math.cos(angle) * orbit))
                        .add(new Vector3f(up).mul((float) Math.sin(angle) * orbit * 0.45f)).normalize();
                disc(v, m, p, i == 4 ? 0.035f : i == 5 ? 0.03f : 0.016f, colors[i], 24, 0.92f);
            }
        }
        if (mode == 3) {
            Vector3f hole = new Vector3f(-0.35f, 0.7f, -0.6f).normalize();
            for (int i = 6; i >= 1; i--) disc(v, m, hole, 0.13f + i * 0.02f, 0x20000000 | accent, 48, 0.94f);
            Vector3f side = new Vector3f(hole).cross(0, 1, 0).normalize();
            Vector3f up = new Vector3f(side).cross(hole).normalize();
            for (int i = 0; i < 500; i++) {
                float[] s = STARS[i];
                float orbit = 0.15f + s[3] * 0.22f;
                double angle = time * (0.09 / orbit) + i * 0.618;
                Vector3f p = new Vector3f(hole)
                        .add(new Vector3f(side).mul((float) Math.cos(angle) * orbit))
                        .add(new Vector3f(up).mul((float) Math.sin(angle) * orbit * 0.25f)).normalize();
                disc(v, m, p, 0.004f, s[3] < 0.4f ? 0xD0FFE0B0 : 0xB0000000 | accent, 6, 0.93f);
            }
            disc(v, m, hole, 0.135f, 0xFFFFFFFF, 48, 0.92f);
            disc(v, m, hole, 0.125f, 0xFF000000, 48, 0.91f);
        }
    }

    private static void dome(VertexConsumer v, Matrix4f m) {
        int rings = 12;
        int parts = 24;
        for (int i = 0; i < rings; i++) {
            for (int j = 0; j < parts; j++) {
                point(v, m, i, j, rings, parts);
                point(v, m, i + 1, j, rings, parts);
                point(v, m, i + 1, j + 1, rings, parts);
                point(v, m, i, j + 1, rings, parts);
            }
        }
    }

    private static void point(VertexConsumer v, Matrix4f m, int i, int j, int rings, int parts) {
        double lat = Math.PI * i / rings - Math.PI / 2;
        double lon = 2 * Math.PI * j / parts;
        float d = distance;
        v.vertex(m, (float) (Math.cos(lat) * Math.cos(lon)) * d, (float) Math.sin(lat) * d,
                (float) (Math.cos(lat) * Math.sin(lon)) * d).color(i > rings / 2 ? 0xF205040F : 0xF2120C2A);
    }

    private static void disc(VertexConsumer v, Matrix4f m, Vector3f direction, float radius, int color, int parts, float depth) {
        float d = distance * depth;
        Vector3f side = new Vector3f(direction).cross(Math.abs(direction.y) > 0.99f ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0)).normalize();
        Vector3f up = new Vector3f(side).cross(direction).normalize();
        Vector3f center = new Vector3f(direction).mul(d);
        for (int i = 0; i < parts; i += 2) {
            v.vertex(m, center.x, center.y, center.z).color(color);
            for (int j = 0; j < 3; j++) {
                double a = 2 * Math.PI * (i + j) / parts;
                float cos = (float) Math.cos(a) * radius * d;
                float sin = (float) Math.sin(a) * radius * d;
                v.vertex(m, center.x + side.x * cos + up.x * sin, center.y + side.y * cos + up.y * sin,
                        center.z + side.z * cos + up.z * sin).color(color);
            }
        }
    }
}
