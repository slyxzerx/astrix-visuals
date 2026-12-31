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
    public static final String[] NAMES = {"Космос", "Солнечная система", "Чёрная дыра", "Галактика", "Туманность", "Аврора", "Закат", "Шейдер: полосы", "Шейдер: вихрь", "Halloween", "Лава", "Galaxy"};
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

        if (mode == 6 || mode >= 10) {
            paintScene(mc, mode);
            double drift = mode == 6 ? 0.03 : mode == 10 ? 0.003 : mode == 11 ? 0.025 : 0.012;
            dome(context.consumers().getBuffer(layer("scene")), m, time * drift, 0xFFFFFFFF);
            return;
        }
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


    private static net.minecraft.client.texture.NativeImageBackedTexture scene;
    private static int sceneMode;

    /** Each scene is painted once, when it is chosen: every pixel from the direction it is seen in. */
    private static void paintScene(MinecraftClient mc, int mode) {
        if (scene != null && sceneMode == mode) return;
        sceneMode = mode;
        int w = 1024, h = 512;
        boolean fresh = scene == null;
        if (fresh) scene = new net.minecraft.client.texture.NativeImageBackedTexture(new net.minecraft.client.texture.NativeImage(w, h, false));
        var image = scene.getImage();
        double[] c = new double[3];
        for (int py = 0; py < h; py++) {
            double lat = Math.PI / 2 - Math.PI * (py + 0.5) / h;
            for (int px = 0; px < w; px++) {
                double lon = Math.PI * 2 * (px + 0.5) / w;
                double x = Math.cos(lat) * Math.cos(lon), y = Math.sin(lat), z = Math.cos(lat) * Math.sin(lon);
                if (mode == 6) northern(c, lon, y, x, z);
                else if (mode == 10) halloween(c, x, y, z, px, py);
                else if (mode == 11) lava(c, x, y, z);
                else galaxy(c, x, y, z);
                image.setColorArgb(px, py, 0xFF000000 | channel(c[0]) << 16 | channel(c[1]) << 8 | channel(c[2]));
            }
        }
        if (mode == 10) {
            // A few bats around the moon
            int[][] bats = {{-70, -20, 9}, {-28, 12, 7}, {44, -34, 8}, {66, -6, 11}, {38, 30, 6}, {-52, 34, 5}};
            int cx = w / 4, cy = (int) (h * (0.5 - 22.0 / 180));
            for (int[] bat : bats) {
                for (int dx = -bat[2]; dx <= bat[2]; dx++) {
                    double k = Math.abs(dx) / (double) bat[2];
                    int top = (int) (-Math.sin(k * Math.PI) * bat[2] * 0.35), thick = 1 + (int) ((1 - k) * bat[2] * 0.3);
                    for (int dy = top; dy < top + thick; dy++) image.setColorArgb(cx + bat[0] + dx, cy + bat[1] + dy, 0xFF0A0408);
                }
            }
        }
        if (fresh) mc.getTextureManager().registerTexture(Identifier.of("astrix", "textures/sky/scene.png"), scene);
        scene.setFilter(true, false);
        scene.upload();
    }

    private static int channel(double v) {
        return (int) Math.max(0, Math.min(255, v));
    }

    private static double hash(int x, int y, int z) {
        int n = x * 374761393 + y * 668265263 + z * 1274126177;
        n = (n ^ (n >>> 13)) * 1103515245;
        return ((n ^ (n >>> 16)) & 0xFFFF) / 65535.0;
    }

    private static double noise(double x, double y, double z) {
        int ix = (int) Math.floor(x), iy = (int) Math.floor(y), iz = (int) Math.floor(z);
        double fx = x - ix, fy = y - iy, fz = z - iz;
        fx = fx * fx * (3 - 2 * fx);
        fy = fy * fy * (3 - 2 * fy);
        fz = fz * fz * (3 - 2 * fz);
        double a = hash(ix, iy, iz) + (hash(ix + 1, iy, iz) - hash(ix, iy, iz)) * fx;
        double b = hash(ix, iy + 1, iz) + (hash(ix + 1, iy + 1, iz) - hash(ix, iy + 1, iz)) * fx;
        double d = hash(ix, iy, iz + 1) + (hash(ix + 1, iy, iz + 1) - hash(ix, iy, iz + 1)) * fx;
        double e = hash(ix, iy + 1, iz + 1) + (hash(ix + 1, iy + 1, iz + 1) - hash(ix, iy + 1, iz + 1)) * fx;
        double near = a + (b - a) * fy, far = d + (e - d) * fy;
        return near + (far - near) * fz;
    }

    private static double cloud(double x, double y, double z) {
        return noise(x, y, z) * 0.53 + noise(x * 2.1, y * 2.1, z * 2.1) * 0.27 + noise(x * 4.3, y * 4.3, z * 4.3) * 0.13
                + noise(x * 8.7, y * 8.7, z * 8.7) * 0.07;
    }

    private static double smooth(double from, double to, double v) {
        double k = Math.max(0, Math.min(1, (v - from) / (to - from)));
        return k * k * (3 - 2 * k);
    }

    private static void mix(double[] c, double r, double g, double b, double k) {
        c[0] += (r - c[0]) * k;
        c[1] += (g - c[1]) * k;
        c[2] += (b - c[2]) * k;
    }

    /** Wide wavy bands: white in the middle, then cyan, then green below. */
    private static void northern(double[] c, double lon, double y, double x, double z) {
        c[0] = 1;
        c[1] = 3;
        c[2] = 10;
        for (int band = 0; band < 2; band++) {
            double middle = 0.3 + band * 0.32 + 0.12 * Math.sin(lon * (3 + band) + band * 2) + (cloud(x * 3, band * 7, z * 3) - 0.5) * 0.35;
            double far = (y - middle) / (0.13 - band * 0.03);
            double curtain = 0.55 + 0.45 * noise(x * 7, band * 3, z * 7);
            double light = Math.exp(-far * far * (far > 0 ? 0.7 : 1.3)) * curtain * (1 - band * 0.35);
            mix(c, 45, 232, 150, smooth(0.02, 0.35, light));
            mix(c, 90, 232, 255, smooth(0.3, 0.6, light));
            mix(c, 222, 235, 255, smooth(0.58, 0.85, light));
        }
    }

    private static void halloween(double[] c, double x, double y, double z, int px, int py) {
        c[0] = 112;
        c[1] = 36;
        c[2] = 14;
        mix(c, 40, 14, 54, smooth(0.0, 0.3, y));
        mix(c, 11, 5, 18, smooth(0.35, 0.9, y));
        double clouds = smooth(0.52, 0.75, cloud(x * 3, y * 14, z * 3)) * (1 - smooth(0.15, 0.4, y));
        mix(c, 24, 8, 16, clouds * 0.7);
        if (y > 0.12 && hash(px, py, 3) > 0.9985) mix(c, 235, 225, 255, 0.4 + 0.6 * hash(px, py, 9));
        // The moon stands towards +z, a quarter of the way round the picture
        double up = Math.toRadians(22);
        double far = Math.acos(Math.max(-1, Math.min(1, y * Math.sin(up) + z * Math.cos(up))));
        mix(c, 190, 60, 50, Math.exp(-far * far * 45) * 0.75);
        double face = smooth(0.115, 0.108, far);
        if (face > 0) {
            double spots = smooth(0.45, 0.7, cloud(x * 26, y * 26, z * 26));
            mix(c, 255 - spots * 50, 196 - spots * 70, 128 - spots * 60, face);
        }
    }

    /** Fiery clouds with streaks running away from one bright point. */
    private static void lava(double[] c, double x, double y, double z) {
        double swirl = cloud(x * 2.2, y * 2.2, z * 2.2);
        double fire = cloud(x * 3.5 + swirl * 3, y * 3.5 - swirl * 2, z * 3.5 + swirl * 2);
        double angle = Math.atan2(x, z);
        double streak = noise(Math.sin(angle) * 9, Math.cos(angle) * 9, 4);
        double heat = smooth(0.38, 0.72, fire) + smooth(0.62, 0.85, streak) * smooth(0.95, 0.35, y) * 0.55;
        c[0] = c[1] = c[2] = 0;
        mix(c, 70, 6, 0, smooth(0.05, 0.3, heat));
        mix(c, 225, 55, 0, smooth(0.3, 0.6, heat));
        mix(c, 255, 135, 0, smooth(0.6, 0.85, heat));
        mix(c, 225, 240, 75, smooth(0.85, 1.15, heat));
    }

    /** Blue clouds streaming from a warm glow overhead. */
    private static void galaxy(double[] c, double x, double y, double z) {
        double flat = Math.sqrt(x * x + z * z) + 1.0e-6;
        double from = Math.acos(Math.max(-1, Math.min(1, y)));
        double wisps = cloud(x / flat * 4.5 + from, z / flat * 4.5, from * 2.4);
        c[0] = 3;
        c[1] = 3;
        c[2] = 7;
        mix(c, 44, 66, 140, smooth(0.45, 0.72, wisps) * (0.65 + 0.35 * noise(x * 11, y * 11, z * 11)));
        mix(c, 150, 170, 250, smooth(0.66, 0.86, wisps));
        mix(c, 95, 90, 70, Math.exp(-from * from * 6) * 0.85);
        mix(c, 255, 240, 205, Math.exp(-from * from * 60));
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
