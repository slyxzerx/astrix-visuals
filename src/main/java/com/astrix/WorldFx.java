package com.astrix;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** All effects drawn in the world. Depth tested, and never shown for invisible entities. */
public final class WorldFx {
    private record Mark(Vec3d pos, long time) {}

    private static final ArrayDeque<Mark> trail = new ArrayDeque<>();
    private static final List<Mark> jumps = new ArrayList<>();
    private static final float[][] SEEDS = new float[1500][4];
    private static boolean wasOnGround;

    private static MinecraftClient mc;
    private static Matrix4f m;
    private static Vec3d camera;
    private static VertexConsumer quads;
    private static WorldRenderContext context;
    private static Vector3f right, up;

    public static void register() {
        Random random = new Random(11);
        for (float[] s : SEEDS) for (int i = 0; i < 4; i++) s[i] = random.nextFloat();
        WorldRenderEvents.AFTER_ENTITIES.register(WorldFx::render);
    }

    public static void tick(MinecraftClient client) {
        var player = client.player;
        if (player == null) {
            trail.clear();
            jumps.clear();
            return;
        }
        long now = System.currentTimeMillis();
        boolean ground = player.isOnGround();
        if (wasOnGround && !ground && player.getVelocity().y > 0) jumps.add(new Mark(player.getPos(), now));
        wasOnGround = ground;
        jumps.removeIf(j -> now - j.time > 600 + Features.value("jumpCircle", 1) * 1400);
        if (player.squaredDistanceTo(player.prevX, player.prevY, player.prevZ) > 0.001) trail.addFirst(new Mark(player.getPos(), now));
        long life = (long) (250 + Features.value("trails", 1) * 2000);
        while (!trail.isEmpty() && now - trail.peekLast().time > life) trail.removeLast();
    }

    private static void render(WorldRenderContext ctx) {
        mc = MinecraftClient.getInstance();
        if (ctx.consumers() == null || ctx.matrixStack() == null || mc.player == null || mc.world == null) return;
        context = ctx;
        m = ctx.matrixStack().peek().getPositionMatrix();
        camera = ctx.camera().getPos();
        right = new Vector3f(1, 0, 0).rotate(ctx.camera().getRotation());
        up = new Vector3f(0, 1, 0).rotate(ctx.camera().getRotation());
        float delta = ctx.tickCounter().getTickDelta(false);
        double time = System.currentTimeMillis() / 1000.0;
        int rgb = Config.accent() & 0xFFFFFF;
        Vec3d me = mc.player.getLerpedPos(delta);
        boolean third = !mc.options.getPerspective().isFirstPerson() && !mc.player.isInvisible();

        if (Config.flag("blockOverlay")) block(rgb, time);
        if (Config.flag("hitbox")) hitboxes(rgb, delta);
        if (Config.flag("targetEsp")) targetEsp(rgb, delta, time);
        if (Config.flag("chinaHat") && third) hat(me, rgb, time);
        if (Config.flag("nimb") && third) nimb(me, rgb, time);
        if (Config.flag("jumpCircle")) jumpCircles(rgb);
        if (Config.flag("trails")) trails(rgb);
        if (Config.flag("hitBubble")) bubble(rgb);
        if (Config.flag("particles")) particles(rgb, time);
        if (Config.flag("weather")) weather(rgb, time);
    }

    // ---- primitives (world coordinates) ----

    private static void quad(Vec3d a, int ca, Vec3d b, int cb, Vec3d c, int cc, Vec3d d, int cd) {
        quads = context.consumers().getBuffer(RenderLayer.getDebugQuads());
        vertex(a, ca);
        vertex(b, cb);
        vertex(c, cc);
        vertex(d, cd);
    }

    private static void vertex(Vec3d p, int color) {
        quads.vertex(m, (float) (p.x - camera.x), (float) (p.y - camera.y), (float) (p.z - camera.z)).color(color);
    }

    private static void line(Vec3d a, Vec3d b, float width, int color) {
        Vec3d direction = b.subtract(a);
        Vec3d side = direction.crossProduct(camera.subtract(a)).normalize().multiply(width / 2);
        quad(a.add(side), color, b.add(side), color, b.subtract(side), color, a.subtract(side), color);
    }

    private static Vec3d around(Vec3d center, double angle, double radius) {
        return center.add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius);
    }

    private static void ring(Vec3d center, double radius, double width, int color) {
        for (int i = 0; i < 64; i++) {
            double a = Math.PI * 2 * i / 64, b = Math.PI * 2 * (i + 1) / 64;
            quad(around(center, a, radius), color, around(center, b, radius), color,
                    around(center, b, radius - width), color, around(center, a, radius - width), color);
        }
    }

    /** Soft glow or star facing the camera. */
    private static void sprite(String name, Vec3d pos, float size, int color) {
        VertexConsumer out = context.consumers().getBuffer(
                RenderLayer.getGuiTextured(Identifier.of("astrix", "textures/sky/" + name + ".png")));
        Vector3f c = new Vector3f((float) (pos.x - camera.x), (float) (pos.y - camera.y), (float) (pos.z - camera.z));
        float[][] corners = {{-1, 1, 0, 0}, {-1, -1, 0, 1}, {1, -1, 1, 1}, {1, 1, 1, 0}};
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < 4; i++) {
                float[] k = corners[pass == 0 ? i : 3 - i];
                out.vertex(m, c.x + (right.x * k[0] + up.x * k[1]) * size, c.y + (right.y * k[0] + up.y * k[1]) * size,
                        c.z + (right.z * k[0] + up.z * k[1]) * size).texture(k[2], k[3]).color(color);
            }
        }
    }

    private static int alpha(float a, int rgb) {
        return ((int) (Math.max(0, Math.min(1, a)) * 255) << 24) | rgb;
    }

    private static void box(Box b, float width, int color, boolean corners) {
        double[] xs = {b.minX, b.maxX}, ys = {b.minY, b.maxY}, zs = {b.minZ, b.maxZ};
        for (double y : ys) for (double z : zs) edge(new Vec3d(b.minX, y, z), new Vec3d(b.maxX, y, z), width, color, corners);
        for (double x : xs) for (double z : zs) edge(new Vec3d(x, b.minY, z), new Vec3d(x, b.maxY, z), width, color, corners);
        for (double x : xs) for (double y : ys) edge(new Vec3d(x, y, b.minZ), new Vec3d(x, y, b.maxZ), width, color, corners);
    }

    private static void edge(Vec3d a, Vec3d b, float width, int color, boolean corners) {
        if (!corners) {
            line(a, b, width, color);
            return;
        }
        line(a, a.lerp(b, 0.25), width, color);
        line(b, b.lerp(a, 0.25), width, color);
    }

    private static void fill(Box b, int color) {
        Vec3d a = new Vec3d(b.minX, b.minY, b.minZ), c = new Vec3d(b.maxX, b.minY, b.minZ);
        Vec3d d = new Vec3d(b.maxX, b.minY, b.maxZ), e = new Vec3d(b.minX, b.minY, b.maxZ);
        Vec3d h = new Vec3d(0, b.maxY - b.minY, 0);
        quad(a, color, c, color, d, color, e, color);
        quad(a.add(h), color, c.add(h), color, d.add(h), color, e.add(h), color);
        quad(a, color, c, color, c.add(h), color, a.add(h), color);
        quad(c, color, d, color, d.add(h), color, c.add(h), color);
        quad(d, color, e, color, e.add(h), color, d.add(h), color);
        quad(e, color, a, color, a.add(h), color, e.add(h), color);
    }

    // ---- features ----

    private static void block(int rgb, double time) {
        if (!(mc.crosshairTarget instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;
        BlockPos pos = hit.getBlockPos();
        var shape = mc.world.getBlockState(pos).getOutlineShape(mc.world, pos);
        if (shape.isEmpty()) return;
        Box b = shape.getBoundingBox().offset(pos).expand(0.004);
        int style = Features.style("blockOverlay");
        float a = Features.value("blockOverlay", 0);
        if (style == 2) a *= 0.6f + 0.4f * (float) Math.sin(time * 4);
        if (style != 1) fill(b, alpha(a * 0.55f, rgb));
        box(b, 0.014f, alpha(0.95f, rgb), false);
    }

    private static void hitboxes(int rgb, float delta) {
        float width = 0.005f + Features.value("hitbox", 0) * 0.04f;
        int style = Features.style("hitbox");
        for (Entity e : mc.world.getEntities()) {
            if (e == mc.player || !(e instanceof LivingEntity) || e.isInvisible() || e.squaredDistanceTo(mc.player) > 1024
                    || !mc.player.canSee(e)) continue;
            Box b = e.getBoundingBox().offset(e.getLerpedPos(delta).subtract(e.getPos()));
            if (style == 2) fill(b, alpha(0.22f, rgb));
            box(b, width, alpha(0.95f, rgb), style == 1);
        }
    }

    private static void targetEsp(int rgb, float delta, double seconds) {
        Entity t = mc.targetedEntity;
        if (t == null && System.currentTimeMillis() - Combat.hitTime < 3000) t = Combat.target;
        if (!(t instanceof LivingEntity) || !t.isAlive() || t.isInvisible() || t.getWorld() != mc.world || !mc.player.canSee(t)) return;
        Vec3d at = t.getLerpedPos(delta);
        float h = t.getHeight();
        double r = t.getWidth() * (0.6 + Features.value("targetEsp", 0) * 0.8);
        double time = seconds * (0.3 + Features.value("targetEsp", 1) * 1.4);
        int style = Features.style("targetEsp");

        if (style == 0) {
            double y = h * (0.5 + 0.5 * Math.sin(time * 2.4));
            double tail = -Math.cos(time * 2.4) * h * 0.3;
            Vec3d c = at.add(0, y, 0);
            for (int i = 0; i < 72; i++) {
                double a = Math.PI * 2 * i / 72, b = Math.PI * 2 * (i + 1) / 72;
                quad(around(c, a, r), alpha(0.8f, rgb), around(c, b, r), alpha(0.8f, rgb),
                        around(c.add(0, tail, 0), b, r), rgb, around(c.add(0, tail, 0), a, r), rgb);
                line(around(c, a, r), around(c, b, r), 0.025f, 0xFFFFFFFF);
            }
        } else if (style == 1) {
            for (int ghost = 0; ghost < 3; ghost++) {
                for (int i = 0; i < 40; i++) {
                    double a = time * 3 - i * 0.055 + ghost * Math.PI * 2 / 3;
                    double y = h * 0.5 + Math.sin(a * 0.7 + ghost * 2) * h * 0.35;
                    float fade = 1 - i / 40f;
                    sprite("glow", around(at.add(0, y, 0), a, r), 0.05f + 0.13f * fade, alpha(fade * 0.8f, rgb));
                    if (i == 0) sprite("glow", around(at.add(0, y, 0), a, r), 0.07f, 0xFFFFFFFF);
                }
            }
        } else if (style == 2) {
            for (int i = 0; i < 10; i++) {
                double a = time * 1.2 + i * Math.PI / 5;
                Vec3d c = around(at.add(0, h * (0.15 + 0.7 * (i % 3) / 2.0) + Math.sin(time * 2 + i) * 0.08, 0), a, r * 1.15);
                crystal(c, 0.07f, 0.18f, rgb);
                sprite("glow", c, 0.3f, alpha(0.45f, rgb));
            }
        } else {
            Vec3d c = at.add(0, h * (0.5 + 0.4 * Math.sin(time * 2)), 0);
            for (int i = 0; i < 4; i++) {
                double a = time * 1.5 + i * Math.PI / 2, b = a + Math.PI / 2;
                line(around(c, a, r * 1.3), around(c, b, r * 1.3), 0.05f, alpha(0.95f, rgb));
                sprite("glow", around(c, a, r * 1.3), 0.18f, alpha(0.9f, rgb));
            }
        }
    }

    private static void crystal(Vec3d c, float r, float h, int rgb) {
        Vec3d[] side = {c.add(r, 0, 0), c.add(0, 0, r), c.add(-r, 0, 0), c.add(0, 0, -r)};
        for (int i = 0; i < 4; i++) {
            Vec3d a = side[i], b = side[(i + 1) % 4];
            int light = alpha(i % 2 == 0 ? 0.9f : 0.65f, rgb);
            quad(c.add(0, h, 0), 0xF0FFFFFF, a, light, b, light, c.add(0, h, 0), 0xF0FFFFFF);
            quad(c.add(0, -h, 0), alpha(0.5f, rgb), a, light, b, light, c.add(0, -h, 0), alpha(0.5f, rgb));
        }
    }

    private static void hat(Vec3d me, int rgb, double time) {
        double r = 0.35 + Features.value("chinaHat", 0) * 0.6;
        double h = 0.1 + Features.value("chinaHat", 1) * 0.6;
        Vec3d base = me.add(0, mc.player.getHeight() + 0.05, 0);
        Vec3d tip = base.add(0, h, 0);
        int style = Features.style("chinaHat");
        for (int i = 0; i < 48; i++) {
            double a = Math.PI * 2 * i / 48, b = Math.PI * 2 * (i + 1) / 48;
            int color = style == 1 ? java.awt.Color.HSBtoRGB((float) (i / 48.0 + time * 0.2), 0.6f, 1f) & 0xFFFFFF : rgb;
            if (style != 2) {
                quad(tip, alpha(0.75f, color), around(base, a, r), alpha(0.4f, color),
                        around(base, b, r), alpha(0.4f, color), tip, alpha(0.75f, color));
            } else if (i % 4 == 0) {
                line(tip, around(base, a, r), 0.012f, alpha(0.9f, color));
            }
            line(around(base, a, r), around(base, b, r), 0.015f, alpha(1f, color));
        }
    }

    private static void nimb(Vec3d me, int rgb, double time) {
        double r = 0.2 + Features.value("nimb", 0) * 0.4;
        Vec3d c = me.add(0, mc.player.getHeight() + 0.28 + Math.sin(time * 2) * 0.04, 0);
        int style = Features.style("nimb");
        if (style == 2) {
            for (int i = 0; i < 10; i++) sprite("star", around(c, time + i * Math.PI / 5, r), 0.09f, alpha(1f, rgb));
            return;
        }
        ring(c, r, 0.04, alpha(0.95f, rgb));
        if (style == 1) ring(c.add(0, 0.09, 0), r * 0.7, 0.03, alpha(0.8f, rgb));
        for (int i = 0; i < 24; i++) sprite("glow", around(c, i * Math.PI / 12, r - 0.02), 0.07f, alpha(0.35f, rgb));
    }

    private static void jumpCircles(int rgb) {
        double life = 600 + Features.value("jumpCircle", 1) * 1400;
        double max = 0.5 + Features.value("jumpCircle", 0) * 2.5;
        int style = Features.style("jumpCircle");
        for (Mark j : jumps) {
            double t = Math.min(1, (System.currentTimeMillis() - j.time) / life);
            double r = max * (1 - Math.pow(1 - t, 3));
            float fade = (float) (1 - t);
            Vec3d c = j.pos.add(0, 0.03, 0);
            if (style == 3) {
                for (int i = 0; i < 16; i++) sprite("star", around(c, i * Math.PI / 8 + t * 2, r), 0.16f * fade + 0.03f, alpha(fade, rgb));
                ring(c, r, 0.02, alpha(fade * 0.6f, rgb));
            } else if (style == 2) {
                for (int i = 0; i < 64; i++) {
                    double a = Math.PI * 2 * i / 64, b = Math.PI * 2 * (i + 1) / 64;
                    quad(around(c, a, r), alpha(fade, rgb), around(c, b, r), alpha(fade, rgb),
                            around(c, b, r * 0.3), rgb, around(c, a, r * 0.3), rgb);
                }
            } else {
                ring(c, r, 0.08, alpha(fade, rgb));
                if (style == 1) ring(c, r * 0.65, 0.05, alpha(fade * 0.8f, 0xFFFFFF));
            }
        }
    }

    private static void trails(int rgb) {
        if (mc.options.getPerspective().isFirstPerson() && trail.size() < 2) return;
        double width = 0.05 + Features.value("trails", 0) * 0.7;
        long life = (long) (250 + Features.value("trails", 1) * 2000);
        double height = Features.value("trails", 2) * 1.6;
        float soft = Features.value("trails", 3);
        int style = Features.style("trails");
        long now = System.currentTimeMillis();
        Mark previous = null;
        int i = 0;
        for (Mark p : trail) {
            float fade = Math.max(0, 1 - (now - p.time) / (float) life);
            float[] seed = SEEDS[i % SEEDS.length];
            if (style == 0 || style == 4) {
                if (previous != null) {
                    float prevFade = Math.max(0, 1 - (now - previous.time) / (float) life);
                    if (style == 0) {
                        ribbon(previous.pos, p.pos, 0.05, 0.05 + height, alpha(prevFade * 0.6f, rgb), alpha(fade * 0.6f, rgb));
                    } else {
                        for (double y : new double[]{0.2, 0.2 + height}) {
                            line(previous.pos.add(0, y, 0), p.pos.add(0, y, 0), (float) width * 0.25f, alpha(fade, rgb));
                        }
                    }
                    if (soft > 0.05f) line(previous.pos.add(0, height / 2 + 0.05, 0), p.pos.add(0, height / 2 + 0.05, 0),
                            (float) width, alpha(fade * soft * 0.35f, rgb));
                }
            } else {
                Vec3d at = p.pos.add((seed[0] - 0.5) * width, 0.1 + seed[1] * height, (seed[2] - 0.5) * width);
                float size = (float) (0.04 + width * 0.15);
                if (style == 1) sprite("star", at, size * 1.8f * fade, alpha(fade, rgb));
                else if (style == 3) sprite("glow", at, size * fade, alpha(1f, i % 3 == 0 ? 0xFFFFFF : rgb));
                else if (i % 3 == 0) {
                    sprite("glow", at, size * 3 * fade, alpha(fade * (0.4f + soft * 0.5f), rgb));
                    sprite("star", at, size * 1.5f, alpha(fade, 0xFFFFFF));
                }
            }
            previous = p;
            i++;
        }
    }

    private static void ribbon(Vec3d a, Vec3d b, double low, double high, int ca, int cb) {
        quad(a.add(0, low, 0), ca, b.add(0, low, 0), cb, b.add(0, high, 0), cb, a.add(0, high, 0), ca);
    }

    private static void bubble(int rgb) {
        long age = System.currentTimeMillis() - Combat.hitTime;
        if (Combat.hitAt == null || age > 500) return;
        float t = age / 500f;
        float size = (0.3f + Features.value("hitBubble", 0) * 1.2f) * (0.2f + t * 0.8f);
        int style = Features.style("hitBubble");
        if (style == 1) sprite("glow", Combat.hitAt, size, alpha(1 - t, rgb));
        else if (style == 2) {
            for (int i = 0; i < 10; i++) {
                float[] s = SEEDS[i];
                Vec3d out = new Vec3d(s[0] - 0.5, s[1] - 0.5, s[2] - 0.5).normalize().multiply(size);
                sprite("star", Combat.hitAt.add(out), 0.12f * (1 - t) + 0.02f, alpha(1 - t, rgb));
            }
        } else {
            for (int i = 0; i < 40; i++) {
                double a = Math.PI * 2 * i / 40, b = Math.PI * 2 * (i + 1) / 40;
                line(facing(Combat.hitAt, a, size), facing(Combat.hitAt, b, size), 0.04f * (1 - t) + 0.008f, alpha(1 - t, rgb));
            }
        }
    }

    private static Vec3d facing(Vec3d c, double angle, double radius) {
        double x = Math.cos(angle) * radius, y = Math.sin(angle) * radius;
        return c.add(right.x * x + up.x * y, right.y * x + up.y * y, right.z * x + up.z * y);
    }

    private static double wrap(double value, double center, double span) {
        return center + (((value - center) % span) + span * 1.5) % span - span / 2;
    }

    private static void particles(int rgb, double time) {
        int count = 20 + (int) (Features.value("particles", 0) * 400);
        float size = 0.02f + Features.value("particles", 1) * 0.12f;
        int style = Features.style("particles");
        for (int i = 0; i < count; i++) {
            float[] s = SEEDS[i];
            double x = wrap(s[0] * 24 + Math.sin(time * 0.3 + s[3] * 9), camera.x, 24);
            double y = wrap(s[1] * 12 + time * (style == 2 ? 0.4 : 0.08), camera.y, 12);
            double z = wrap(s[2] * 24 + Math.cos(time * 0.25 + s[3] * 7), camera.z, 24);
            float twinkle = 0.5f + 0.5f * (float) Math.sin(time * 2 + s[3] * 20);
            sprite(style == 1 ? "star" : "glow", new Vec3d(x, y, z), style == 2 ? size * 1.5f : size,
                    alpha(style == 2 ? 0.35f : twinkle, rgb));
        }
    }

    private static void weather(int rgb, double time) {
        int count = 100 + (int) (Features.value("weather", 0) * 1300);
        int style = Features.style("weather");
        double fall = style == 0 ? 14 : style == 1 ? 1.4 : 6;
        for (int i = 0; i < count; i++) {
            float[] s = SEEDS[i];
            double x = wrap(s[0] * 28 + (style == 1 ? Math.sin(time + s[3] * 9) * 0.5 : 0), camera.x, 28);
            double z = wrap(s[2] * 28, camera.z, 28);
            double y = wrap(s[1] * 18 - time * fall * (0.8 + s[3] * 0.4), camera.y + 3, 18);
            Vec3d p = new Vec3d(x, y, z);
            // Nothing falls under a roof
            if (!mc.world.isSkyVisible(BlockPos.ofFloored(p))) continue;
            if (style == 0) line(p, p.add(0.03, 0.55, 0), 0.012f, 0x80BFD6FF);
            else if (style == 1) sprite("glow", p, 0.05f + s[3] * 0.04f, 0xF0FFFFFF);
            else {
                line(p, p.add(0.15, 0.7, 0), 0.015f, alpha(0.55f, rgb));
                sprite("star", p, 0.09f, alpha(1f, rgb));
            }
        }
    }
}
