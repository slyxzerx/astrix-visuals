package com.astrix;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.util.Identifier;
import net.minecraft.world.World;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Textured space skies drawn far behind the terrain, so blocks still cover them. */
public final class Sky {
    public static final String[] NAMES = {"Космос", "Солнечная система", "Чёрная дыра", "Галактика", "Туманность", "Сияние", "Закат", "Шейдер: полосы", "Шейдер: вихрь"};
    private static float distance;

    public static void register() {
        WorldRenderEvents.AFTER_ENTITIES.register(Sky::render);
    }

    private static RenderLayer layer(String name) {
        return RenderLayer.getGuiTextured(Identifier.of("astrix", "textures/sky/" + name + ".png"));
    }

    private static void render(WorldRenderContext context) {
        int mode = Config.flag("sky") ? Features.style("sky") + 1 : 0;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mode == 0 || context.consumers() == null || context.matrixStack() == null
                || mc.world == null || mc.world.getRegistryKey() != World.OVERWORLD) return;
        // Beyond the loaded terrain but inside the far clipping plane
        distance = mc.options.getClampedViewDistance() * 16f * 2.2f;
        Matrix4f m = context.matrixStack().peek().getPositionMatrix();
        double time = System.currentTimeMillis() / 1000.0;

        if (mode >= 8) {
            dome(context.consumers().getBuffer(layer("space")), m, 0, 0xFF000000);
            stripes(context.consumers().getBuffer(RenderLayer.getLightning()), m, time, mode == 9);
            return;
        }

        String texture = mode == 4 ? "galaxy" : mode == 5 ? "nebula" : mode == 7 ? "sunset" : "space";
        dome(context.consumers().getBuffer(layer(texture)), m, mode == 7 ? 0 : time * 0.0008, 0xFFFFFFFF);
        if (mode == 6) aurora(context.consumers().getBuffer(RenderLayer.getLightning()), m, time);

        if (mode == 2) {
            Vector3f sun = new Vector3f(0.2f, 0.75f, -0.62f).normalize();
            sprite(context.consumers().getBuffer(layer("sun")), m, sun, 0.2f, 0.95f, 0, 0, 1, 1);
            Vector3f side = new Vector3f(sun).cross(0, 1, 0).normalize();
            Vector3f up = new Vector3f(side).cross(sun).normalize();
            float[] radius = {0.014f, 0.022f, 0.025f, 0.018f, 0.052f, 0.06f, 0.032f, 0.03f};
            for (int i = 0; i < radius.length; i++) {
                double angle = time * 0.2 / (i + 1) + i * 2.1;
                float orbit = 0.2f + i * 0.09f;
                Vector3f p = new Vector3f(sun)
                        .add(new Vector3f(side).mul((float) Math.cos(angle) * orbit))
                        .add(new Vector3f(up).mul((float) Math.sin(angle) * orbit * 0.45f)).normalize();
                sprite(context.consumers().getBuffer(layer("planet" + i)), m, p, radius[i], 0.93f - i * 0.002f, 0, 0, 1, 1);
            }
        }
        if (mode == 3) {
            int frame = (int) (System.currentTimeMillis() / 90 % 30);
            float u = (frame % 6) / 6f;
            float v = (frame / 6) / 5f;
            sprite(context.consumers().getBuffer(layer("blackhole")), m, new Vector3f(-0.35f, 0.62f, -0.7f).normalize(),
                    0.5f + Features.value("sky", 0) * 0.6f, 0.92f, u, v, u + 1 / 6f, v + 1 / 5f);
        }
    }

    /** Glowing bands that bend and drift over a black sky. */
    private static void stripes(VertexConsumer out, Matrix4f m, double time, boolean vortex) {
        int first = Config.colorOf("sky") & 0xFFFFFF;
        int second = Config.text("sky.second.rgb", "").isEmpty() ? 0x30C8FF : Config.colorOf("sky.second") & 0xFFFFFF;
        double width = 0.006 + Features.value("sky", 1) * 0.09;
        int count = 4 + (int) (Features.value("sky", 2) * 28);
        double bend = 0.03 + Features.value("sky", 3) * 0.35;
        double speed = 0.1 + Features.value("sky", 4) * 1.6;
        int parts = 120;
        for (int i = 0; i < count; i++) {
            double phase = i * 2.39996, t = time * speed * (0.6 + i % 5 * 0.12);
            int rgb = i % 2 == 0 ? first : second;
            double lift = -0.15 + 1.25 * ((i * 0.618034) % 1);
            Vector3f[] last = null;
            int lastAlpha = 0;
            for (int k = 0; k <= parts; k++) {
                double u = k / (double) parts;
                double turn, high;
                if (vortex) {
                    turn = i * Math.PI * 2 / count + u * (2.5 + bend * 6) + t * 0.15 + Math.sin(u * 9 - t + phase) * bend * 0.5;
                    high = -0.1 + u * 1.55;
                } else {
                    turn = u * Math.PI * 2;
                    high = lift + Math.sin(turn * (2 + i % 3) + t + phase) * bend + Math.sin(turn * 5 - t * 1.4 + phase) * bend * 0.35;
                }
                // Three points across: transparent edge, bright core, transparent edge
                Vector3f[] now = new Vector3f[3];
                for (int e = 0; e < 3; e++) {
                    double a = turn + (vortex ? (e - 1) * width : 0), b = high + (vortex ? 0 : (e - 1) * width);
                    now[e] = new Vector3f((float) (Math.cos(b) * Math.cos(a)), (float) Math.sin(b), (float) (Math.cos(b) * Math.sin(a)))
                            .mul(distance * 0.9f);
                }
                double flow = vortex ? Math.sin(Math.PI * u) : 0.55 + 0.45 * Math.sin(turn * 3 - t * 2 + phase);
                int alpha = (int) (200 * Math.max(0, Math.min(1, flow)));
                if (last != null) {
                    for (int e = 0; e < 2; e++) {
                        Vector3f[] quad = {last[e], now[e], now[e + 1], last[e + 1]};
                        int[] shade = {e == 1 ? lastAlpha : 0, e == 1 ? alpha : 0, e == 0 ? alpha : 0, e == 0 ? lastAlpha : 0};
                        for (int n = 0; n < 4; n++) out.vertex(m, quad[n].x, quad[n].y, quad[n].z).color(shade[n] << 24 | rgb);
                        for (int n = 3; n >= 0; n--) out.vertex(m, quad[n].x, quad[n].y, quad[n].z).color(shade[n] << 24 | rgb);
                    }
                }
                last = now;
                lastAlpha = alpha;
            }
        }
    }

    private static void aurora(VertexConsumer out, Matrix4f m, double time) {
        Config.use("sky");
        int accent = Config.accent() & 0xFFFFFF;
        Config.use(null);
        float d = distance * 0.9f;
        for (int band = 0; band < 3; band++) {
            int color = band == 1 ? accent : band == 0 ? 0x30FF9A : 0x30C8FF;
            for (int i = 0; i < 90; i++) {
                Vector3f[] low = new Vector3f[2], high = new Vector3f[2];
                for (int e = 0; e < 2; e++) {
                    double a = -2.6 + (i + e) * 0.058 + band * 0.7;
                    double wave = Math.sin(a * 3 + time * 0.35 + band * 2) * 0.09 + Math.sin(a * 7 - time * 0.5) * 0.04;
                    double base = 0.32 + band * 0.13 + wave;
                    low[e] = new Vector3f((float) Math.cos(a), (float) base, (float) Math.sin(a)).normalize().mul(d);
                    high[e] = new Vector3f((float) Math.cos(a), (float) (base + 0.34), (float) Math.sin(a)).normalize().mul(d);
                }
                int alpha = (int) (60 + 45 * Math.sin(i * 0.7 + time * 1.3 + band));
                int bottom = (alpha << 24) | color;
                Vector3f[] quad = {low[0], low[1], high[1], high[0]};
                int[] shade = {bottom, bottom, color, color};
                for (int k = 0; k < 4; k++) out.vertex(m, quad[k].x, quad[k].y, quad[k].z).color(shade[k]);
                for (int k = 3; k >= 0; k--) out.vertex(m, quad[k].x, quad[k].y, quad[k].z).color(shade[k]);
            }
        }
    }

    private static void dome(VertexConsumer out, Matrix4f m, double turn, int color) {
        int rings = 32;
        int parts = 64;
        for (int i = 0; i < rings; i++) {
            for (int j = 0; j < parts; j++) {
                int[][] quad = {{i, j}, {i + 1, j}, {i + 1, j + 1}, {i, j + 1}};
                // Both windings, so the face is visible from inside
                for (int k = 0; k < 4; k++) point(out, m, quad[k], rings, parts, turn, color);
                for (int k = 3; k >= 0; k--) point(out, m, quad[k], rings, parts, turn, color);
            }
        }
    }

    private static void point(VertexConsumer out, Matrix4f m, int[] at, int rings, int parts, double turn, int color) {
        double lat = Math.PI / 2 - Math.PI * at[0] / rings;
        double lon = 2 * Math.PI * at[1] / parts + turn % (2 * Math.PI);
        float d = distance;
        out.vertex(m, (float) (Math.cos(lat) * Math.cos(lon)) * d, (float) Math.sin(lat) * d, (float) (Math.cos(lat) * Math.sin(lon)) * d)
                .texture(at[1] / (float) parts, at[0] / (float) rings).color(color);
    }

    private static void sprite(VertexConsumer out, Matrix4f m, Vector3f direction, float radius, float depth,
                               float u0, float v0, float u1, float v1) {
        float d = distance * depth;
        Vector3f side = new Vector3f(direction).cross(0, 1, 0).normalize().mul(radius * d);
        Vector3f up = new Vector3f(side).cross(direction).normalize().mul(radius * d);
        Vector3f c = new Vector3f(direction).mul(d);
        float[][] corner = {{-1, 1, u0, v0}, {-1, -1, u0, v1}, {1, -1, u1, v1}, {1, 1, u1, v0}};
        for (int k = 0; k < 4; k++) corner(out, m, c, side, up, corner[k]);
        for (int k = 3; k >= 0; k--) corner(out, m, c, side, up, corner[k]);
    }

    private static void corner(VertexConsumer out, Matrix4f m, Vector3f c, Vector3f side, Vector3f up, float[] p) {
        out.vertex(m, c.x + side.x * p[0] + up.x * p[1], c.y + side.y * p[0] + up.y * p[1], c.z + side.z * p[0] + up.z * p[1])
                .texture(p[2], p[3]).color(0xFFFFFFFF);
    }
}
