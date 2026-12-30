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
            paint(mc, mode == 9);
            double speed = 0.01 + Features.value("sky", 4) * 0.14;
            scroll = (float) (System.currentTimeMillis() % 1000000 / 1000.0 * speed % 1);
            dome(context.consumers().getBuffer(layer("shader")), m, 0, 0xFFFFFFFF);
            scroll = 0;
            return;
        }

        String texture = mode == 4 ? "galaxy" : mode == 5 ? "nebula" : mode == 7 ? "sunset" : "space";
        dome(context.consumers().getBuffer(layer(texture)), m, mode == 7 ? 0 : time * 0.0008, 0xFFFFFFFF);
        if (mode == 6) aurora(context.consumers().getBuffer(RenderLayer.getLightning()), m, time);

        if (mode == 2) {
            Vector3f sun = new Vector3f(0.2f, 0.75f, -0.62f).normalize();
            sprite(context.consumers().getBuffer(layer("bodies")), m, sun, 0.2f, 0.95f, 2 / 3f, 2 / 3f, 1, 1);
            Vector3f side = new Vector3f(sun).cross(0, 1, 0).normalize();
            Vector3f up = new Vector3f(side).cross(sun).normalize();
            float[] radius = {0.014f, 0.022f, 0.025f, 0.018f, 0.052f, 0.06f, 0.032f, 0.03f};
            for (int i = 0; i < radius.length; i++) {
                double angle = time * 0.2 / (i + 1) + i * 2.1;
                float orbit = 0.2f + i * 0.09f;
                Vector3f p = new Vector3f(sun)
                        .add(new Vector3f(side).mul((float) Math.cos(angle) * orbit))
                        .add(new Vector3f(up).mul((float) Math.sin(angle) * orbit * 0.45f)).normalize();
                // All planets and the sun share one picture, three in a row
                float pu = i % 3 / 3f, pv = i / 3 / 3f;
                sprite(context.consumers().getBuffer(layer("bodies")), m, p, radius[i], 0.93f - i * 0.002f, pu, pv, pu + 1 / 3f, pv + 1 / 3f);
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

    private static net.minecraft.client.texture.NativeImageBackedTexture painted;
    private static String paintedKey = "";
    private static long paintedAt;
    private static float scroll;

    /**
     * Stripes over black, some straight and some bent. The picture repeats from top to bottom,
     * so it is painted only when a setting changes and then simply slides upwards.
     */
    private static void paint(MinecraftClient mc, boolean vortex) {
        int first = Config.colorOf("sky") & 0xFFFFFF;
        int second = Config.text("sky.second.rgb", "").isEmpty() ? 0x30C8FF : Config.colorOf("sky.second") & 0xFFFFFF;
        float thick = Features.value("sky", 1), many = Features.value("sky", 2), bend = Features.value("sky", 3);
        String key = vortex + " " + first + " " + second + " " + thick + " " + many + " " + bend;
        long now = System.currentTimeMillis();
        if (painted != null && (key.equals(paintedKey) || now - paintedAt < 200)) return;
        paintedKey = key;
        paintedAt = now;
        int w = 1024, h = 512;
        float[] r = new float[w * h], g = new float[w * h], b = new float[w * h];
        int count = 6 + (int) (many * 30);
        double width = 1.5 + thick * 16;
        for (int i = 0; i < count; i++) {
            int rgb = i % 2 == 0 ? first : second;
            double centre = (i + 0.5 + Math.sin(i * 12.9898) * 0.35) * w / count;
            double amp = i % 3 == 0 ? 0 : bend * 90 * (0.4 + (i * 0.618034) % 1);
            for (int y = 0; y < h; y++) {
                double a = y * Math.PI * 2 / h;
                double at = centre + amp * Math.sin(a * (1 + i % 2) + i * 2.4) + (vortex ? y * (double) w / h : 0);
                double light = 0.25 + 0.75 * Math.pow(0.5 + 0.5 * Math.sin(a * (1 + i % 3) + i * 1.7), 2);
                int reach = (int) (width * 3) + 2;
                for (int d = -reach; d <= reach; d++) {
                    int x = (int) Math.floor(at) + d;
                    double far = (x + 0.5 - at) / width;
                    double core = Math.exp(-far * far * 5), v = (core + 0.45 * Math.exp(-far * far * 0.7)) * light;
                    double white = core * core * light * 0.55;
                    int p = y * w + Math.floorMod(x, w);
                    r[p] += (float) ((rgb >> 16 & 255) * v + 255 * white);
                    g[p] += (float) ((rgb >> 8 & 255) * v + 255 * white);
                    b[p] += (float) ((rgb & 255) * v + 255 * white);
                }
            }
        }
        boolean fresh = painted == null;
        if (fresh) painted = new net.minecraft.client.texture.NativeImageBackedTexture(new net.minecraft.client.texture.NativeImage(w, h, false));
        var image = painted.getImage();
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int p = y * w + x;
                image.setColorArgb(x, y, 0xFF000000 | (int) Math.min(255, r[p]) << 16 | (int) Math.min(255, g[p]) << 8
                        | (int) Math.min(255, b[p]));
            }
        }
        if (fresh) mc.getTextureManager().registerTexture(Identifier.of("astrix", "textures/sky/shader.png"), painted);
        painted.setFilter(true, false);
        painted.upload();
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
                .texture(at[1] / (float) parts, at[0] / (float) rings + scroll).color(color);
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
