package com.astrix;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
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
    private static final float[][] SEEDS = new float[4000][4];
    private static boolean wasOnGround;
    /** Floor height under the last tick spent standing. */
    private static double standing;
    private static final ArrayDeque<Vec3d> history = new ArrayDeque<>();
    private record Star(Vec3d pos, long time, float seed) {}

    private static final ArrayDeque<Star> stars = new ArrayDeque<>();
    private static final Random chance = new Random();

    private static MinecraftClient mc;
    private static Matrix4f m;
    private static Vec3d camera;
    private static VertexConsumerProvider.Immediate buffers;
    private static Vector3f right, up;

    private record Print(Vec3d pos, double angle, long time) {}

    private static final List<Print> prints = new ArrayList<>();
    private static final List<BlockPos> floor = new ArrayList<>();
    private static Vec3d lastPrint = Vec3d.ZERO;
    private static boolean left;
    private static int ticks;

    /** Finds the open top faces around the player. */
    private static void scan(MinecraftClient client) {
        floor.clear();
        var world = client.world;
        BlockPos me = client.player.getBlockPos();
        for (int dx = -14; dx <= 14; dx++) {
            for (int dz = -14; dz <= 14; dz++) {
                if (dx * dx + dz * dz > 196) continue;
                for (int dy = 4; dy >= -6; dy--) {
                    BlockPos pos = me.add(dx, dy, dz);
                    if (world.getBlockState(pos).isSideSolidFullSquare(world, pos, net.minecraft.util.math.Direction.UP)
                            && world.getBlockState(pos.up()).isAir() && world.isSkyVisible(pos.up())) {
                        floor.add(pos);
                        break;
                    }
                }
            }
        }
    }

    private static void snow() {
        int a = (int) (170 + Features.value("snowGround", 0) * 80);
        for (BlockPos p : floor) {
            double y = p.getY() + 1.012;
            int shade = 244;
            int color = a << 24 | (shade - 8) << 16 | (shade - 3) << 8 | 255;
            quad(new Vec3d(p.getX(), y, p.getZ()), color, new Vec3d(p.getX(), y, p.getZ() + 1), color,
                    new Vec3d(p.getX() + 1, y, p.getZ() + 1), color, new Vec3d(p.getX() + 1, y, p.getZ()), color);
        }
    }

    private static void footprints() {
        long stay = (long) (4000 + Features.value("footprints", 0) * 26000);
        for (Print p : prints) {
            float fade = Math.max(0, 1 - (System.currentTimeMillis() - p.time) / (float) stay);
            int color = alpha(fade * 0.75f, 0x53627E);
            Vec3d c = p.pos.add(0, 0.028, 0);
            Vec3d forward = new Vec3d(Math.cos(p.angle), 0, Math.sin(p.angle));
            for (int part = 0; part < 2; part++) {
                Vec3d middle = c.add(forward.multiply(part == 0 ? 0.07 : -0.09));
                double length = part == 0 ? 0.1 : 0.065;
                double width = part == 0 ? 0.075 : 0.065;
                for (int i = 0; i < 32; i++) {
                    double a = Math.PI * 2 * i / 32, b = Math.PI * 2 * (i + 1) / 32;
                    Vec3d side = new Vec3d(-forward.z, 0, forward.x);
                    Vec3d pa = middle.add(forward.multiply(Math.cos(a) * length)).add(side.multiply(Math.sin(a) * width));
                    Vec3d pb = middle.add(forward.multiply(Math.cos(b) * length)).add(side.multiply(Math.sin(b) * width));
                    quad(middle, color, pa, color, pb, color, middle, color);
                }
            }
        }
    }

    /** Glossy patches with rain ripples. They tint and shine; they do not mirror the world. */
    private static void puddles(double time) {
        float shine = Features.value("puddles", 0);
        float amount = 0.08f + Features.value("puddles", 1) * 0.45f;
        int tint = Config.accent() & 0xFFFFFF;
        for (BlockPos p : floor) {
            int hash = Math.floorMod(p.getX() * 73428767 ^ p.getZ() * 9122719, 1000);
            if (hash >= amount * 1000) continue;
            float[] s = SEEDS[hash];
            Vec3d c = new Vec3d(p.getX() + 0.5 + (s[0] - 0.5) * 0.3, p.getY() + 1.02, p.getZ() + 0.5 + (s[1] - 0.5) * 0.3);
            double radius = 0.3 + s[2] * 0.4;
            for (int i = 0; i < 48; i++) {
                double a = Math.PI * 2 * i / 48, b = Math.PI * 2 * (i + 1) / 48;
                double ra = radius * (1 + 0.18 * Math.sin(a * 3 + hash)), rb = radius * (1 + 0.18 * Math.sin(b * 3 + hash));
                quad(c, alpha(0.2f + shine * 0.3f, 0x2B3A5C), around(c, a, ra), alpha(0.05f, 0x2B3A5C),
                        around(c, b, rb), alpha(0.05f, 0x2B3A5C), c, alpha(0.2f + shine * 0.3f, 0x2B3A5C));
                glow(c, alpha(shine * 0.12f, tint), around(c, a, ra * 0.8), tint, around(c, b, rb * 0.8), tint, c, alpha(shine * 0.12f, tint));
            }
            float wave = (float) ((time * 1.3 + s[3]) % 1);
            ring(c.add(0, 0.004, 0), radius * 0.8 * wave, 0.012, alpha((1 - wave) * (0.25f + shine * 0.4f), 0xDCE8FF));
        }
    }

    static final float[] SWORD_DEFAULTS = {0.4f, 0.4f, 0.5f, 0.4f, 0.25f, 0.5f};
    /** Butterflies of the trail: each appears, flutters for a moment and fades, like the stars. */
    private static final ArrayDeque<Star> moths = new ArrayDeque<>();
    private static float swordYaw = Float.NaN;
    private static long swordFrame;

    public static void register() {
        Random random = new Random(11);
        for (float[] s : SEEDS) for (int i = 0; i < 4; i++) s[i] = random.nextFloat();
        WorldRenderEvents.AFTER_TRANSLUCENT.register(WorldFx::render);
        WorldRenderEvents.AFTER_TRANSLUCENT.register(KillFx::render);
    }

    public static void tick(MinecraftClient client) {
        var player = client.player;
        if (player == null) {
            trail.clear();
            jumps.clear();
            stars.clear();
            moths.clear();
            history.clear();
            swordYaw = Float.NaN;
            return;
        }
        history.addFirst(player.getPos());
        if (history.size() > 80) history.removeLast();
        // A teleport must not stretch the followers across the map
        if (player.squaredDistanceTo(player.prevX, player.prevY, player.prevZ) > 100) history.clear();
        KillFx.tick(client);
        long now = System.currentTimeMillis();
        boolean ground = player.isOnGround();
        if (wasOnGround && !ground && player.getVelocity().y > 0) jumps.add(new Mark(new Vec3d(player.getX(), standing, player.getZ()), now));
        if (ground) standing = player.getY();
        wasOnGround = ground;
        if (++ticks % 10 == 0 && (Config.flag("snowGround") || Config.flag("puddles"))) scan(client);
        long stay = (long) (4000 + Features.value("footprints", 0) * 26000);
        prints.removeIf(p -> now - p.time > stay);
        if (Config.flag("footprints") && ground && player.squaredDistanceTo(lastPrint) > 0.42) {
            Vec3d step = player.getPos().subtract(lastPrint);
            double angle = Math.atan2(step.z, step.x);
            left = !left;
            Vec3d side = new Vec3d(-Math.sin(angle), 0, Math.cos(angle)).multiply(left ? 0.14 : -0.14);
            prints.add(new Print(player.getPos().add(side), angle, now));
            lastPrint = player.getPos();
        }
        jumps.removeIf(j -> now - j.time > 600 + Features.value("jumpCircle", 1) * 1400);
        if (player.squaredDistanceTo(player.prevX, player.prevY, player.prevZ) > 0.001) trail.addFirst(new Mark(player.getPos(), now));
        long life = (long) (250 + Features.value("trails", 1) * 2000);
        while (!trail.isEmpty() && now - trail.peekLast().time > (Features.style("trails") == 8 ? life + 1000 : life)) trail.removeLast();

        int kind = Features.style("trails");
        if (Config.flag("trails") && (kind == 1 || kind == 3) && player.squaredDistanceTo(player.prevX, player.prevY, player.prevZ) > 0.001) {
            double width = 0.15 + Features.value("trails", 0) * 1.2;
            double height = 0.2 + Features.value("trails", 2) * 1.6;
            int count = 1 + Math.round(Features.value("trails", 4) * 10);
            Vec3d from = new Vec3d(player.prevX, player.prevY, player.prevZ);
            for (int i = 0; i < count; i++) {
                Vec3d at = from.lerp(player.getPos(), chance.nextDouble()).add((chance.nextDouble() - 0.5) * width,
                        0.1 + chance.nextDouble() * height, (chance.nextDouble() - 0.5) * width);
                stars.addFirst(new Star(at, now, chance.nextFloat()));
            }
        }
        if (Config.flag("trails") && kind == 5 && player.squaredDistanceTo(player.prevX, player.prevY, player.prevZ) > 0.001
                && chance.nextFloat() < 0.12f + Features.value("trails", 4) * 0.75f) {
            double width = 0.6 + Features.value("trails", 0) * 1.6;
            double height = 0.3 + Features.value("trails", 2) * 1.6;
            moths.addFirst(new Star(player.getPos().add((chance.nextDouble() - 0.5) * width,
                    0.2 + chance.nextDouble() * height, (chance.nextDouble() - 0.5) * width), now, chance.nextFloat()));
        }
        while (moths.size() > 120 || !moths.isEmpty() && now - moths.peekLast().time > mothLife()) moths.removeLast();
        while (stars.size() > 900 || !stars.isEmpty() && now - stars.peekLast().time > life * 2) stars.removeLast();
    }

    /** Prepares the drawing helpers for a pass. */
    static void begin(WorldRenderContext ctx) {
        mc = MinecraftClient.getInstance();
        buffers = mc.getBufferBuilders().getEntityVertexConsumers();
        m = ctx.matrixStack() == null ? new Matrix4f() : ctx.matrixStack().peek().getPositionMatrix();
        camera = ctx.camera().getPos();
        right = new Vector3f(1, 0, 0).rotate(ctx.camera().getRotation());
        up = new Vector3f(0, 1, 0).rotate(ctx.camera().getRotation());
    }

    /** Textured quad seen from both sides. */
    static void textured(String name, Vec3d[] p, float[] u, float[] v, int color) {
        VertexConsumer out = buffers.getBuffer(RenderLayer.getGuiTextured(Identifier.of("astrix", "textures/fx/" + name + ".png")));
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < 4; i++) {
                int k = pass == 0 ? i : 3 - i;
                out.vertex(m, (float) (p[k].x - camera.x), (float) (p[k].y - camera.y), (float) (p[k].z - camera.z))
                        .texture(u[k], v[k]).color(color);
            }
        }
    }

    private static int colour(String key) {
        Config.use(key);
        return Config.accent() & 0xFFFFFF;
    }

    private static void render(WorldRenderContext ctx) {
        mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.world == null) return;
        buffers = mc.getBufferBuilders().getEntityVertexConsumers();
        m = ctx.matrixStack() == null ? new Matrix4f() : ctx.matrixStack().peek().getPositionMatrix();
        camera = ctx.camera().getPos();
        right = new Vector3f(1, 0, 0).rotate(ctx.camera().getRotation());
        up = new Vector3f(0, 1, 0).rotate(ctx.camera().getRotation());
        float delta = ctx.tickCounter().getTickDelta(false);
        double time = System.currentTimeMillis() / 1000.0;
        int rgb = Config.accent() & 0xFFFFFF;
        Vec3d me = mc.player.getLerpedPos(delta);
        boolean third = !mc.options.getPerspective().isFirstPerson() && !mc.player.isInvisible();

        // Water is already on screen here; without depth writes glows never cut holes into anything
        buffers.draw();
        RenderSystem.depthMask(false);
        if (Config.flag("blockOverlay")) block(colour("blockOverlay"), time);
        if (Config.flag("hitbox")) hitboxes(colour("hitbox"), delta);
        if (Config.flag("targetEsp")) {
            targetEsp(colour("targetEsp"), delta, time);
            fade = 1f;
        }
        if (Config.flag("chinaHat") && third) hat(me, colour("chinaHat"), time, delta);
        if (Config.flag("nimb") && third) nimb(me, colour("nimb"), time);
        if (Config.flag("jumpCircle")) jumpCircles(colour("jumpCircle"));
        if (Config.flag("hitRange")) hitRange();
        if (Config.flag("trails")) trails(colour("trails"));
        if (Config.flag("hitBubble")) bubble(colour("hitBubble"));
        if (Config.flag("particles")) particles(colour("particles"), time);
        if (Config.flag("puddles")) {
            Config.use("puddles");
            puddles(time);
        }
        if (Config.flag("snowGround")) snow();
        if (Config.flag("footprints")) footprints();
        if (Config.flag("weather")) weather(colour("weather"), time);
        flush();
        RenderSystem.depthMask(true);
        Config.use(null);
    }

    // ---- primitives (world coordinates) ----

    /** Coloured geometry is collected and sent once, so thousands of particles cost two draw calls. */
    private static final class Batch {
        float[] xyz = new float[3 * 4096];
        int[] color = new int[4096];
        int size;

        void add(Vec3d p, int argb) {
            if (size == color.length) {
                color = java.util.Arrays.copyOf(color, size * 2);
                xyz = java.util.Arrays.copyOf(xyz, size * 6);
            }
            if (fade < 1f) argb = (int) ((argb >>> 24) * fade) << 24 | (argb & 0xFFFFFF);
            xyz[size * 3] = (float) (p.x - camera.x);
            xyz[size * 3 + 1] = (float) (p.y - camera.y);
            xyz[size * 3 + 2] = (float) (p.z - camera.z);
            color[size++] = argb;
        }

        void send(RenderLayer layer) {
            if (size == 0) return;
            VertexConsumer out = buffers.getBuffer(layer);
            for (int i = 0; i < size; i++) out.vertex(m, xyz[i * 3], xyz[i * 3 + 1], xyz[i * 3 + 2]).color(color[i]);
            size = 0;
        }
    }

    private static final Batch solid = new Batch(), light = new Batch();

    static void flush() {
        solid.send(RenderLayer.getDebugQuads());
        light.send(RenderLayer.getLightning());
        buffers.draw();
    }

    static void quad(Vec3d a, int ca, Vec3d b, int cb, Vec3d c, int cc, Vec3d d, int cd) {
        solid.add(a, ca);
        solid.add(b, cb);
        solid.add(c, cc);
        solid.add(d, cd);
    }

    static void line(Vec3d a, Vec3d b, float width, int color) {
        Vec3d direction = b.subtract(a);
        Vec3d side = direction.crossProduct(camera.subtract(a)).normalize().multiply(width / 2);
        quad(a.add(side), color, b.add(side), color, b.subtract(side), color, a.subtract(side), color);
    }

    static Vec3d around(Vec3d center, double angle, double radius) {
        return center.add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius);
    }

    private static void ring(Vec3d center, double radius, double width, int color) {
        for (int i = 0; i < 128; i++) {
            double a = Math.PI * 2 * i / 128, b = Math.PI * 2 * (i + 1) / 128;
            quad(around(center, a, radius), color, around(center, b, radius), color,
                    around(center, b, radius - width), color, around(center, a, radius - width), color);
        }
    }

    /** Glow or star facing the camera. Built from smooth geometry, so it stays sharp at any resolution. */
    static void sprite(String name, Vec3d pos, float size, int color) {
        int rgb = color & 0xFFFFFF;
        float a = (color >>> 24) / 255f;
        if (name.equals("glow")) {
            disc(pos, size * 0.35, alpha(a * 0.9f, rgb), alpha(a * 0.35f, rgb));
            halo(pos, size * 0.35, size, alpha(a * 0.35f, rgb), rgb);
            return;
        }
        disc(pos, size * 0.22, alpha(a, 0xFFFFFF), alpha(a * 0.8f, rgb));
        halo(pos, size * 0.22, size * 0.6, alpha(a * 0.35f, rgb), rgb);
        for (int i = 0; i < 4; i++) {
            double angle = i * Math.PI / 2;
            Vec3d tip = facing(pos, angle, size);
            glow(pos, alpha(a, rgb), facing(pos, angle + Math.PI / 2, size * 0.11), rgb, tip, rgb, facing(pos, angle - Math.PI / 2, size * 0.11), rgb);
        }
    }

    private static void disc(Vec3d c, double r, int inner, int outer) {
        int n = r < 0.06 ? 6 : r < 0.3 ? 16 : 32; // small particles need fewer sides
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * i / n, b = Math.PI * 2 * (i + 1) / n;
            glow(c, inner, facing(c, a, r), outer, facing(c, b, r), outer, c, inner);
        }
    }

    private static void halo(Vec3d c, double from, double to, int inner, int outer) {
        int n = to < 0.06 ? 6 : to < 0.3 ? 16 : 32; // small particles need fewer sides
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * i / n, b = Math.PI * 2 * (i + 1) / n;
            glow(facing(c, a, from), inner, facing(c, a, to), outer, facing(c, b, to), outer, facing(c, b, from), inner);
        }
    }

    static int alpha(float a, int rgb) {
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
        float edge = 0.004f + Features.value("blockOverlay", 1) * 0.035f;
        if (style == 2) a *= 0.6f + 0.4f * (float) Math.sin(time * 4);
        if (style == 0 || style == 2) fill(b, alpha(a * 0.55f, rgb));
        else if (style >= 3) faces(b, style, a, rgb, time);
        box(b, edge, alpha(0.95f, rgb), false);
        double[] xs = {b.minX, b.maxX}, ys = {b.minY, b.maxY}, zs = {b.minZ, b.maxZ};
        for (double y : ys) for (double z : zs) beam(new Vec3d(b.minX, y, z), new Vec3d(b.maxX, y, z), edge, rgb, 0.4f);
        for (double x : xs) for (double z : zs) beam(new Vec3d(x, b.minY, z), new Vec3d(x, b.maxY, z), edge, rgb, 0.4f);
        for (double x : xs) for (double y : ys) beam(new Vec3d(x, y, b.minZ), new Vec3d(x, y, b.maxZ), edge, rgb, 0.4f);
    }

    /** One face of a box: a corner and its two sides. */
    private record Face(Vec3d o, Vec3d u, Vec3d v) {
        Vec3d at(double x, double y) {
            return o.add(u.multiply(x)).add(v.multiply(y));
        }
    }

    /** Animated patterns on the faces that look at the camera. */
    private static void faces(Box b, int style, float a, int rgb, double time) {
        Vec3d x = new Vec3d(b.maxX - b.minX, 0, 0), y = new Vec3d(0, b.maxY - b.minY, 0), z = new Vec3d(0, 0, b.maxZ - b.minZ);
        Vec3d low = new Vec3d(b.minX, b.minY, b.minZ);
        List<Face> seen = new ArrayList<>();
        if (camera.y < b.minY) seen.add(new Face(low, x, z));
        if (camera.y > b.maxY) seen.add(new Face(low.add(y), x, z));
        if (camera.z < b.minZ) seen.add(new Face(low, x, y));
        if (camera.z > b.maxZ) seen.add(new Face(low.add(z), x, y));
        if (camera.x < b.minX) seen.add(new Face(low, z, y));
        if (camera.x > b.maxX) seen.add(new Face(low.add(x), z, y));
        int index = 0;
        for (Face f : seen) {
            index += 17;
            int back = style == 4 ? 0x0B0624 : rgb;
            quad(f.at(0, 0), alpha(a * (style == 4 ? 1.6f : 0.25f), back), f.at(1, 0), alpha(a * (style == 4 ? 1.6f : 0.25f), back),
                    f.at(1, 1), alpha(a * (style == 4 ? 1.6f : 0.25f), back), f.at(0, 1), alpha(a * (style == 4 ? 1.6f : 0.25f), back));
            if (style == 3) web(f, rgb, time);
            else if (style == 4) cosmos(f, index, rgb, time);
            else if (style == 5) {
                for (int row = 0; row < 7; row++) {
                    Vec3d previous = null;
                    for (int i = 0; i <= 20; i++) {
                        double u = i / 20.0;
                        double v = (row + 0.5) / 7 + Math.sin(u * 7 + time * 3 + row) * 0.04;
                        Vec3d p = f.at(u, v);
                        if (previous != null) beam(previous, p, 0.004f, rgb, 0.35f + 0.5f * (float) Math.abs(Math.sin(time * 2 + row)));
                        previous = p;
                    }
                }
            } else {
                for (int i = 1; i < 6; i++) {
                    line(f.at(i / 6.0, 0), f.at(i / 6.0, 1), 0.003f, alpha(0.35f, rgb));
                    line(f.at(0, i / 6.0), f.at(1, i / 6.0), 0.003f, alpha(0.35f, rgb));
                }
                double scan = (time * 0.6) % 1;
                beam(f.at(0, scan), f.at(1, scan), 0.012f, rgb, 0.9f);
                glow(f.at(0, scan), alpha(0.45f, rgb), f.at(1, scan), alpha(0.45f, rgb),
                        f.at(1, Math.max(0, scan - 0.3)), rgb, f.at(0, Math.max(0, scan - 0.3)), rgb);
            }
        }
    }

    private static void web(Face f, int rgb, double time) {
        for (int ring = 0; ring <= 4; ring++) {
            Vec3d previous = null;
            for (int i = 0; i <= 10; i++) {
                double angle = i * Math.PI * 2 / 10 + 0.15;
                double edge = 0.5 / Math.max(Math.abs(Math.cos(angle)), Math.abs(Math.sin(angle)));
                double r = ring == 0 ? edge : edge * (ring / 4.6 + 0.02 * Math.sin(time * 2 + i + ring));
                Vec3d p = f.at(0.5 + Math.cos(angle) * r, 0.5 + Math.sin(angle) * r);
                if (ring == 0) {
                    line(f.at(0.5, 0.5), p, 0.006f, alpha(0.85f, rgb));
                } else if (previous != null) {
                    float wave = (float) Math.pow(0.5 + 0.5 * Math.sin(ring * 1.6 - time * 4), 4);
                    line(previous, p, 0.004f, alpha(0.6f, 0xFFFFFF));
                    if (wave > 0.05f) beam(previous, p, 0.004f, rgb, wave);
                }
                previous = p;
            }
        }
    }

    private static void cosmos(Face f, int index, int rgb, double time) {
        for (int cloud = 0; cloud < 3; cloud++) {
            float[] s = SEEDS[index * 3 + cloud];
            double cx = 0.3 + 0.4 * s[0] + 0.1 * Math.sin(time * 0.6 + cloud), cy = 0.3 + 0.4 * s[1] + 0.1 * Math.cos(time * 0.5 + cloud);
            int color = cloud == 1 ? 0x7A3BFF : cloud == 2 ? 0x2FB8FF : rgb;
            for (int i = 0; i < 20; i++) {
                double p = Math.PI * 2 * i / 20, q = Math.PI * 2 * (i + 1) / 20;
                Vec3d c = f.at(cx, cy);
                glow(c, alpha(0.3f, color), f.at(cx + Math.cos(p) * 0.3, cy + Math.sin(p) * 0.3), color,
                        f.at(cx + Math.cos(q) * 0.3, cy + Math.sin(q) * 0.3), color, c, alpha(0.3f, color));
            }
        }
        for (int i = 0; i < 18; i++) {
            float[] s = SEEDS[100 + index + i];
            float twinkle = 0.5f + 0.5f * (float) Math.sin(time * 3 + s[2] * 20);
            sprite("star", f.at(0.05 + s[0] * 0.9, 0.05 + s[1] * 0.9), 0.015f + s[3] * 0.03f, alpha(twinkle, 0xFFFFFF));
        }
        double fly = (time * 0.7 + index * 0.13) % 1;
        beam(f.at(fly * 0.8, 0.9 - fly * 0.6), f.at(fly * 0.8 + 0.15, 0.9 - fly * 0.6 - 0.11), 0.003f, 0xFFFFFF,
                (float) Math.sin(Math.PI * fly));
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

    private static Entity held;
    private static long heldTime, frameTime;
    private static float shown, fade = 1f;

    /** Additive quad, visible from both sides: this is what makes the glow. */
    static void glow(Vec3d a, int ca, Vec3d b, int cb, Vec3d c, int cc, Vec3d d, int cd) {
        light.add(a, ca);
        light.add(b, cb);
        light.add(c, cc);
        light.add(d, cd);
        light.add(d, cd);
        light.add(c, cc);
        light.add(b, cb);
        light.add(a, ca);
    }

    static void beam(Vec3d a, Vec3d b, float width, int rgb, float strength) {
        beam(a, b, width, width, rgb, strength, strength);
    }

    private static void beam(Vec3d a, Vec3d b, float widthA, float widthB, int rgb, float strengthA, float strengthB) {
        Vec3d direction = b.subtract(a);
        Vec3d sa = direction.crossProduct(camera.subtract(a)).normalize();
        Vec3d sb = direction.crossProduct(camera.subtract(b)).normalize();
        int ca = alpha(strengthA * 0.8f, rgb), cb = alpha(strengthB * 0.8f, rgb);
        for (int side = -1; side <= 1; side += 2) {
            glow(a, ca, b, cb, b.add(sb.multiply(widthB * 2.5 * side)), rgb, a.add(sa.multiply(widthA * 2.5 * side)), rgb);
            glow(a, alpha(strengthA, 0xFFFFFF), b, alpha(strengthB, 0xFFFFFF),
                    b.add(sb.multiply(widthB * 0.4 * side)), rgb, a.add(sa.multiply(widthA * 0.4 * side)), rgb);
        }
    }

    /** The circle you can reach: it changes colour once somebody is close enough to hit. */
    private static void hitRange() {
        double reach = mc.player.getEntityInteractionRange();
        float delta = mc.getRenderTickCounter().getTickDelta(false);
        Vec3d me = mc.player.getLerpedPos(delta), eye = mc.player.getCameraPosVec(delta);
        boolean close = false;
        for (var e : mc.world.getEntities()) {
            if (e != mc.player && e instanceof net.minecraft.entity.LivingEntity l && l.isAlive() && !l.isInvisible()
                    && l.getBoundingBox().squaredMagnitude(eye) <= reach * reach) {
                close = true;
                break;
            }
        }
        int rgb = Config.colorOf(close ? "hitRange.hit" : "hitRange") & 0xFFFFFF;
        int style = Features.style("hitRange");
        double thick = 0.012 + Features.value("hitRange", 0) * 0.07;
        float a = 0.25f + Features.value("hitRange", 1) * 0.75f;
        int n = 160;
        // Radii as shares of the reach, each with its own strength: the neon look is layered light
        double[] radius = new double[5];
        float[] light = new float[5];
        double soft = style == 1 ? thick : thick * 6;
        radius[0] = style >= 3 ? 0 : reach - (style == 1 ? soft : reach * 0.3);
        radius[1] = reach - thick;
        radius[2] = reach;
        radius[3] = reach + thick;
        radius[4] = reach + soft;
        light[0] = style == 4 ? a * 0.16f : style == 3 ? a * 0.12f : 0;
        light[1] = a * (style == 1 ? 0.3f : 0.55f);
        light[2] = a;
        light[3] = a * (style == 1 ? 0.3f : 0.55f);
        light[4] = 0;
        Vec3d[][] p = new Vec3d[n + 1][5];
        for (int i = 0; i <= n; i++) {
            double t = Math.PI * 2 * i / n;
            // One flat ring at the floor you stand on, so a block beside you cannot bend it
            double y = standing + 0.02;
            for (int k = 0; k < 5; k++) p[i][k] = new Vec3d(me.x + Math.cos(t) * radius[k], y, me.z + Math.sin(t) * radius[k]);
        }
        for (int i = 0; i < n; i++) {
            if (style == 2 && i / 4 % 2 == 1) continue;
            for (int k = 0; k < 4; k++) {
                int inner = alpha(light[k], k == 2 ? 0xFFFFFF : rgb), outer = alpha(light[k + 1], k == 1 ? 0xFFFFFF : rgb);
                if (k == 1) outer = alpha(light[2], rgb);
                if (k == 2) inner = alpha(light[2], rgb);
                glow(p[i][k], inner, p[i + 1][k], inner, p[i + 1][k + 1], outer, p[i][k + 1], outer);
            }
            // A light wall above the edge for the neon glow
            if (style == 0 || style == 4) {
                glow(p[i][2], alpha(a * 0.4f, rgb), p[i + 1][2], alpha(a * 0.4f, rgb), p[i + 1][2].add(0, 0.3, 0), rgb,
                        p[i][2].add(0, 0.3, 0), rgb);
            }
        }
    }

    /** Seamless glowing strip of constant width through the points. */
    static void ribbon(Vec3d[] p, float width, int rgb, float strength) {
        Vec3d[] side = new Vec3d[p.length];
        for (int i = 0; i < p.length; i++) {
            Vec3d along = p[Math.min(p.length - 1, i + 1)].subtract(p[Math.max(0, i - 1)]);
            side[i] = along.crossProduct(camera.subtract(p[i])).normalize().multiply(width);
        }
        int core = alpha(strength, 0xFFFFFF), mid = alpha(strength * 0.6f, rgb);
        for (int i = 0; i + 1 < p.length; i++) {
            for (int s = -1; s <= 1; s += 2) {
                glow(p[i], core, p[i + 1], core, p[i + 1].add(side[i + 1].multiply(s)), mid, p[i].add(side[i].multiply(s)), mid);
                glow(p[i].add(side[i].multiply(s)), mid, p[i + 1].add(side[i + 1].multiply(s)), mid,
                        p[i + 1].add(side[i + 1].multiply(s * 4)), rgb, p[i].add(side[i].multiply(s * 4)), rgb);
            }
        }
    }

    /** Seamless flat band between two radii; neighbours share their edges, so nothing overlaps. */
    private static void band(Vec3d c, double r0, double r1, int c0, int c1) {
        int n = 180;
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * i / n, b = Math.PI * 2 * (i + 1) / n;
            glow(around(c, a, r0), c0, around(c, b, r0), c0, around(c, b, r1), c1, around(c, a, r1), c1);
        }
    }

    /** A smooth glowing circle: white-hot core and soft light on both sides. */
    private static void circle(Vec3d c, double r, float width, int rgb, float strength, int parts) {
        double core = width * 0.45, soft = width * 3.5;
        int hot = alpha(strength * 0.55f, 0xFFFFFF);
        band(c, r - core, r, alpha(strength * 0.75f, rgb), hot);
        band(c, r, r + core, hot, alpha(strength * 0.75f, rgb));
        band(c, Math.max(0, r - soft), r - core, rgb, alpha(strength * 0.5f, rgb));
        band(c, r + core, r + soft, alpha(strength * 0.5f, rgb), rgb);
    }

    /** Tapered strip through the points, joined without seams. */
    private static void tail(Vec3d[] p, float width, int rgb, float strength) {
        Vec3d[] side = new Vec3d[p.length];
        for (int i = 0; i < p.length; i++) {
            Vec3d along = p[Math.min(p.length - 1, i + 1)].subtract(p[Math.max(0, i - 1)]);
            side[i] = along.crossProduct(camera.subtract(p[i])).normalize().multiply(width * (1 - i / (double) p.length));
        }
        for (int i = 0; i + 1 < p.length; i++) {
            float fa = 1 - i / (float) (p.length - 1), fb = 1 - (i + 1) / (float) (p.length - 1);
            int ca = alpha(strength * fa, rgb), cb = alpha(strength * fb, rgb);
            glow(p[i], ca, p[i + 1], cb, p[i + 1].add(side[i + 1]), rgb, p[i].add(side[i]), rgb);
            glow(p[i], ca, p[i + 1], cb, p[i + 1].subtract(side[i + 1]), rgb, p[i].subtract(side[i]), rgb);
        }
    }

    private static void comet(Vec3d[] p, float size, int rgb, float strength) {
        tail(p, size * 0.6f, rgb, strength * 0.85f);
        sprite("glow", p[0], size * 2.6f, alpha(strength, rgb));
        disc(p[0], size * 0.5, alpha(strength, 0xFFFFFF), alpha(strength * 0.3f, rgb));
    }

    /** Cheap four-ray star, so thousands of them stay fast. */
    private static void twinkle(Vec3d p, float size, int color) {
        int rgb = color & 0xFFFFFF;
        glow(facing(p, 0, size), rgb, facing(p, Math.PI / 2, size * 0.13), color, facing(p, Math.PI, size), rgb,
                facing(p, -Math.PI / 2, size * 0.13), color);
        glow(facing(p, Math.PI / 2, size), rgb, facing(p, Math.PI, size * 0.13), color, facing(p, -Math.PI / 2, size), rgb,
                facing(p, 0, size * 0.13), color);
    }

    /** Real five-pointed star with a soft light around it. */
    private static void fiveStar(Vec3d p, float size, double turn, int rgb, float a) {
        halo(p, 0, size * 1.7, alpha(a * 0.35f, rgb), rgb);
        for (int i = 0; i < 5; i++) {
            double t = turn + i * Math.PI * 2 / 5 + Math.PI / 2;
            Vec3d tip = facing(p, t, size), l = facing(p, t - Math.PI / 5, size * 0.42), r = facing(p, t + Math.PI / 5, size * 0.42);
            quad(p, alpha(a, 0xFFFFFF), l, alpha(a, rgb), tip, alpha(a, rgb), r, alpha(a, rgb));
        }
    }

    /** Living, visible entities only; armor stands are skipped. */
    private static boolean valid(Entity e) {
        return e instanceof LivingEntity && !(e instanceof net.minecraft.entity.decoration.ArmorStandEntity)
                && e != mc.player && e.isAlive() && !e.isInvisible() && e.getWorld() == mc.world && mc.player.canSee(e);
    }

    private static void targetEsp(int rgb, float delta, double seconds) {
        long millis = System.currentTimeMillis();
        Entity now = mc.targetedEntity;
        if (now == null || !valid(now)) now = millis - Combat.hitTime < 6000 ? Combat.target : null;
        if (now != null && valid(now)) {
            if (now != held) {
                held = now;
                shown = 0;
            }
            heldTime = millis;
        }
        float passed = Math.min(100, millis - frameTime) / 220f;
        frameTime = millis;
        Entity t = held;
        if (t == null || t.isInvisible() || t.getWorld() != mc.world) {
            shown = 0;
            return;
        }
        // Fades in on a new target and out when it is lost, instead of blinking
        boolean keep = millis - heldTime < 900 && valid(t);
        shown = Math.max(0, Math.min(1, shown + (keep ? passed : -passed)));
        if (shown <= 0) return;
        fade = shown * shown * (3 - 2 * shown);
        Vec3d at = t.getLerpedPos(delta);
        float h = t.getHeight();
        double r = t.getWidth() * (0.6 + Features.value("targetEsp", 0) * 0.8) * (1.35 - 0.35 * fade);
        double time = seconds * (0.3 + Features.value("targetEsp", 1) * 1.4);
        Vec3d middle = at.add(0, h * 0.5, 0);

        switch (Features.style("targetEsp")) {
            case 11 -> {
                double big = Math.max(r * 1.25, h * 0.55);
                for (int i = 0; i < 220; i++) {
                    double y = 1 - 2 * (i + 0.5) / 220, ring = Math.sqrt(1 - y * y), a = i * 2.39996 + time;
                    Vec3d p = middle.add(Math.cos(a) * ring * big, y * big, Math.sin(a) * ring * big);
                    float pulse = (float) (0.55 + 0.45 * Math.sin(time * 4 + y * 6));
                    sprite("glow", p, 0.035f + 0.035f * pulse, alpha(0.4f + 0.6f * pulse, rgb));
                }
                circle(middle, big, 0.014f, rgb, 0.8f, 128);
            }
            case 12 -> {
                for (int orbit = 0; orbit < 4; orbit++) {
                    double tilt = -0.9 + orbit * 0.6, turn = orbit * 1.6;
                    Vec3d previous = null;
                    for (int i = 0; i <= 90; i++) {
                        double a = time * 3.2 + orbit * 1.7 - i * 0.035;
                        Vec3d p = middle.add(Math.cos(a) * r * 1.35, Math.sin(a + turn) * tilt * r, Math.sin(a) * r * 1.35);
                        float life = 1 - i / 90f;
                        if (previous != null) beam(previous, p, 0.045f * life, 0.045f * life, rgb, life, life);
                        else sprite("star", p, 0.22f, alpha(1f, rgb));
                        previous = p;
                    }
                }
            }
            case 13 -> {
                for (int i = 0; i < 36; i++) {
                    float[] s = SEEDS[60 + i];
                    double rise = (time * (0.18 + s[1] * 0.2) + s[0]) % 1, a = s[2] * Math.PI * 2 + time * 1.6 + rise * 4;
                    Vec3d p = around(at.add(0, rise * h * 1.3, 0), a, r * (0.8 + s[3] * 0.5));
                    float show = (float) Math.sin(Math.PI * rise);
                    double flip = time * 5 + i;
                    Vec3d tip = facing(p, flip, 0.11), tail = facing(p, flip + Math.PI, 0.11);
                    Vec3d one = facing(p, flip + Math.PI / 2, 0.05 * Math.abs(Math.sin(flip * 0.7))), two = facing(p, flip - Math.PI / 2, 0.05);
                    quad(tip, alpha(show, 0xFFFFFF), one, alpha(show * 0.9f, rgb), tail, alpha(show * 0.5f, rgb), two, alpha(show * 0.9f, rgb));
                    sprite("glow", p, 0.09f, alpha(show * 0.35f, rgb));
                }
            }
            case 14 -> {
                for (int strand = 0; strand < 6; strand++) {
                    Vec3d previous = null;
                    for (int i = 0; i <= 64; i++) {
                        double u = i / 64.0, a = strand * Math.PI / 3 + u * 5 - time * 3;
                        Vec3d p = around(at.add(0, u * h * 1.15, 0), a, r * (1.5 - Math.sin(Math.PI * u) * 0.7));
                        float show = (float) Math.sin(Math.PI * u);
                        if (previous != null) beam(previous, p, 0.022f * show, 0.022f * show, rgb, show, show);
                        previous = p;
                    }
                }
            }
            case 0 -> {
                double y = h * (0.5 + 0.5 * Math.sin(time * 2.4));
                double tail = -Math.cos(time * 2.4) * h * 0.35;
                Vec3d c = at.add(0, y, 0);
                for (int i = 0; i < 128; i++) {
                    double a = Math.PI * 2 * i / 128, b = Math.PI * 2 * (i + 1) / 128;
                    glow(around(c, a, r), alpha(0.55f, rgb), around(c, b, r), alpha(0.55f, rgb),
                            around(c.add(0, tail, 0), b, r), rgb, around(c.add(0, tail, 0), a, r), rgb);
                }
                circle(c, r, 0.025f, rgb, 0.8f, 64);
            }
            case 1 -> {
                for (int ghost = 0; ghost < 3; ghost++) {
                    Vec3d previous = null;
                    for (int i = 0; i <= 70; i++) {
                        double a = time * 3 - i * 0.032 + ghost * Math.PI * 2 / 3;
                        double y = h * 0.5 + Math.sin(a * 0.7 + ghost * 2) * h * 0.38;
                        float life = 1 - i / 70f;
                        Vec3d p = around(at.add(0, y, 0), a, r);
                        if (previous != null) beam(previous, p, 0.06f * (life + 1 / 70f), 0.06f * life, rgb, life + 1 / 70f, life);
                        else {
                            sprite("glow", p, 0.26f, alpha(0.9f, rgb));
                            sprite("star", p, 0.2f, alpha(1f, rgb));
                        }
                        previous = p;
                    }
                }
            }
            case 2 -> {
                for (int i = 0; i < 12; i++) {
                    double a = time * 1.2 + i * Math.PI / 6;
                    Vec3d c = around(at.add(0, h * (0.1 + 0.8 * (i % 4) / 3.0) + Math.sin(time * 2 + i) * 0.08, 0), a, r * 1.2);
                    crystal(c, 0.065f, 0.19f, rgb);
                    Vec3d top = c.add(0, 0.19, 0), bottom = c.add(0, -0.19, 0);
                    for (Vec3d corner : new Vec3d[]{c.add(0.065, 0, 0), c.add(0, 0, 0.065), c.add(-0.065, 0, 0), c.add(0, 0, -0.065)}) {
                        beam(top, corner, 0.004f, rgb, 0.7f);
                        beam(corner, bottom, 0.004f, rgb, 0.5f);
                    }
                    sprite("glow", c, 0.34f, alpha(0.4f, rgb));
                }
            }
            case 3 -> {
                for (int level = 0; level < 2; level++) {
                    Vec3d c = at.add(0, h * (0.5 + (level == 0 ? 0.42 : -0.42) * Math.sin(time * 2)), 0);
                    double spin = time * (level == 0 ? 1.5 : -1.5);
                    for (int i = 0; i < 4; i++) {
                        double a = spin + i * Math.PI / 2;
                        beam(around(c, a, r * 1.3), around(c, a + Math.PI / 2, r * 1.3), 0.03f, rgb, 0.9f);
                        sprite("glow", around(c, a, r * 1.3), 0.2f, alpha(0.9f, rgb));
                    }
                }
            }
            case 4 -> {
                for (int strand = 0; strand < 2; strand++) {
                    for (int i = 0; i < 60; i++) {
                        double a = time * 2 + i * 0.2 + strand * Math.PI, b = a + 0.2;
                        float fade = (float) Math.sin(Math.PI * (i + 0.5) / 60);
                        beam(around(at.add(0, h * i / 60.0, 0), a, r), around(at.add(0, h * (i + 1) / 60.0, 0), b, r), 0.022f, rgb, fade);
                    }
                }
            }
            case 5 -> {
                for (int orbit = 0; orbit < 3; orbit++) {
                    double turn = orbit * Math.PI / 3 + time * 0.4;
                    Vec3d axis = new Vec3d(Math.cos(turn), 0, Math.sin(turn));
                    Vec3d other = new Vec3d(-Math.sin(turn) * 0.6, 0.8 * (orbit == 1 ? -1 : 1), Math.cos(turn) * 0.6);
                    Vec3d previous = null;
                    for (int i = 0; i <= 56; i++) {
                        double a = Math.PI * 2 * i / 56;
                        Vec3d p = middle.add(axis.multiply(Math.cos(a) * r * 1.35)).add(other.multiply(Math.sin(a) * r * 1.35));
                        if (previous != null) beam(previous, p, 0.012f, rgb, 0.6f);
                        previous = p;
                    }
                    double a = time * 3 + orbit * 2;
                    sprite("glow", middle.add(axis.multiply(Math.cos(a) * r * 1.35)).add(other.multiply(Math.sin(a) * r * 1.35)), 0.22f, alpha(1f, rgb));
                }
            }
            case 6 -> {
                Vec3d c = at.add(0, 0.04, 0);
                circle(c, r * 1.8, 0.022f, rgb, 0.9f, 56);
                circle(c, r * 1.45, 0.012f, rgb, 0.7f, 56);
                for (int i = 0; i < 6; i++) {
                    double a = time + i * Math.PI / 3;
                    beam(around(c, a, r * 1.8), around(c, a + Math.PI * 2 / 3, r * 1.8), 0.012f, rgb, 0.8f);
                    sprite("star", around(c, -time * 1.5 + i * Math.PI / 3, r * 1.62).add(0, 0.05, 0), 0.14f, alpha(1f, rgb));
                }
                for (int i = 0; i < 48; i++) {
                    double a = Math.PI * 2 * i / 48, b = Math.PI * 2 * (i + 1) / 48;
                    glow(around(c, a, r * 1.8), alpha(0.3f, rgb), around(c, b, r * 1.8), alpha(0.3f, rgb),
                            around(c.add(0, h * 0.4, 0), b, r * 1.8), rgb, around(c.add(0, h * 0.4, 0), a, r * 1.8), rgb);
                }
            }
            case 7 -> {
                Vec3d c = at.add(0, h + 0.25 + Math.sin(time * 2) * 0.05, 0);
                for (int i = 0; i < 10; i++) {
                    double a = time * 0.8 + i * Math.PI / 5, b = a + Math.PI / 10, d = a + Math.PI / 5;
                    Vec3d tip = around(c.add(0, 0.28, 0), b, r * 0.85);
                    beam(around(c, a, r * 0.75), tip, 0.015f, rgb, 0.9f);
                    beam(tip, around(c, d, r * 0.75), 0.015f, rgb, 0.9f);
                    sprite("star", tip, 0.1f, alpha(1f, rgb));
                }
                circle(c, r * 0.75, 0.02f, rgb, 0.8f, 40);
            }
            case 8 -> {
                Random jitter = new Random(System.currentTimeMillis() / 70);
                for (int bolt = 0; bolt < 5; bolt++) {
                    double a = time + bolt * Math.PI * 2 / 5;
                    Vec3d previous = around(at.add(0, h * 1.15, 0), a, r * 0.4);
                    for (int i = 1; i <= 9; i++) {
                        Vec3d p = around(at.add(0, h * 1.15 * (1 - i / 9.0), 0), a + jitter.nextDouble() * 0.7 - 0.35,
                                r * (0.9 + jitter.nextDouble() * 0.5));
                        beam(previous, p, 0.012f, rgb, 0.85f);
                        previous = p;
                    }
                }
            }
            case 9 -> {
                double size = r * 1.5 * (1 + 0.08 * Math.sin(time * 5));
                for (int i = 0; i < 4; i++) {
                    double a = time * 1.6 + i * Math.PI / 2;
                    Vec3d corner = facing(middle, a, size);
                    beam(corner, facing(middle, a + 0.42, size), 0.028f, rgb, 0.95f);
                    beam(corner, facing(middle, a - 0.42, size), 0.028f, rgb, 0.95f);
                    sprite("glow", corner, 0.2f, alpha(0.9f, rgb));
                }
            }
            case 10 -> {
                for (int i = 0; i < 26; i++) {
                    float[] s = SEEDS[i];
                    double fall = (time * (0.35 + s[1] * 0.4) + s[0]) % 1;
                    Vec3d p = around(at.add(0, h * 1.35 * (1 - fall), 0), s[2] * Math.PI * 2, r * (0.7 + s[3] * 0.7));
                    float fade = (float) Math.sin(Math.PI * fall);
                    sprite("star", p, 0.16f * fade + 0.03f, alpha(fade, rgb));
                    beam(p, p.add(0, 0.3, 0), 0.007f, rgb, fade * 0.6f);
                }
            }
            default -> {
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

    /** Turns a point given relative to the neck (x sideways, y up, z forward) together with the head. */
    private static Vec3d head(Vec3d neck, Vec3d local, double yaw, double pitch) {
        double y = local.y * Math.cos(pitch) - local.z * Math.sin(pitch);
        double z = local.y * Math.sin(pitch) + local.z * Math.cos(pitch);
        return neck.add(local.x * Math.cos(yaw) - z * Math.sin(yaw), y, local.x * Math.sin(yaw) + z * Math.cos(yaw));
    }

    private static void hat(Vec3d me, int rgb, double time, float delta) {
        double r = 0.35 + Features.value("chinaHat", 0) * 0.6;
        double h = 0.1 + Features.value("chinaHat", 1) * 0.6;
        Vec3d neck = me.add(0, mc.player.getHeight() - 0.38, 0);
        double yaw = Math.toRadians(net.minecraft.util.math.MathHelper.lerpAngleDegrees(delta, mc.player.prevHeadYaw, mc.player.headYaw));
        double pitch = Math.toRadians(mc.player.getPitch(delta));
        Vec3d tip = head(neck, new Vec3d(0, 0.43 + h, 0), yaw, pitch);
        int style = Features.style("chinaHat");
        for (int i = 0; i < 96; i++) {
            double a = Math.PI * 2 * i / 96, b = Math.PI * 2 * (i + 1) / 96;
            Vec3d from = head(neck, new Vec3d(Math.cos(a) * r, 0.43, Math.sin(a) * r), yaw, pitch);
            Vec3d to = head(neck, new Vec3d(Math.cos(b) * r, 0.43, Math.sin(b) * r), yaw, pitch);
            int color = style == 1 ? java.awt.Color.HSBtoRGB((float) (i / 96.0 + time * 0.2), 0.6f, 1f) & 0xFFFFFF : rgb;
            if (style != 2) {
                quad(tip, alpha(0.75f, color), from, alpha(0.4f, color),
                        to, alpha(0.4f, color), tip, alpha(0.75f, color));
            } else if (i % 8 == 0) {
                line(tip, from, 0.012f, alpha(0.9f, color));
            }
            line(from, to, 0.015f, alpha(1f, color));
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
            float fade = (float) Math.min(1, (1 - t) * 1.6);
            Vec3d c = j.pos.add(0, 0.012, 0);
            band(c, r * 0.35, r, rgb, alpha(fade * (style == 2 ? 0.65f : 0.22f), rgb));
            switch (style) {
                case 1 -> {
                    circle(c, r, 0.03f, rgb, fade, 0);
                    circle(c, r * 0.68, 0.018f, rgb, fade * 0.8f, 0);
                }
                case 2 -> band(c, r, r * 1.08, alpha(fade * 0.65f, rgb), rgb);
                case 3 -> {
                    circle(c, r, 0.012f, rgb, fade, 0);
                    for (int i = 0; i < 12; i++) {
                        fiveStar(around(c, i * Math.PI / 6 + t * 2, r).add(0, 0.02, 0), 0.11f * fade + 0.02f,
                                t * 6 + i, rgb, fade);
                    }
                }
                case 4 -> {
                    circle(c, r, 0.04f, rgb, fade, 0);
                    circle(c, r * 0.85, 0.02f, rgb, fade * 0.7f, 0);
                    circle(c, r * 0.7, 0.012f, rgb, fade * 0.4f, 0);
                }
                case 11 -> {
                    circle(c, r, 0.012f, rgb, fade * 0.7f, 0);
                    for (int i = 0; i < 90; i++) {
                        double a = i * 2.39996 + t * 3, d = r * Math.sqrt((i + 0.5) / 90);
                        sprite("glow", around(c, a, d).add(0, 0.03 + Math.sin(t * 9 + i) * 0.08 * t + 0.08 * t, 0), 0.04f,
                                alpha(fade, i % 4 == 0 ? 0xFFFFFF : rgb));
                    }
                }
                case 12 -> {
                    for (int arm = 0; arm < 4; arm++) {
                        Vec3d previous = null;
                        for (int i = 0; i <= 40; i++) {
                            double u = i / 40.0, a = arm * Math.PI / 2 + u * 3.2 + t * 4;
                            Vec3d p = around(c, a, r * u).add(0, 0.02, 0);
                            if (previous != null) beam(previous, p, 0.014f, rgb, (float) (fade * u));
                            previous = p;
                        }
                    }
                }
                case 13 -> lotus(c, r, t, rgb, fade);
                case 14 -> frost(c, r, rgb, fade);
                case 5 -> {
                    circle(c, r, 0.022f, rgb, fade, 0);
                    ground("textures/logo.png", c.add(0, 0.01, 0), r * 0.75, t * 3, alpha(fade, rgb));
                }
                case 6 -> {
                    for (int arm = 0; arm < 6; arm++) {
                        Vec3d[] p = new Vec3d[30];
                        for (int i = 0; i < p.length; i++) {
                            double k = 1 - i / (double) (p.length - 1);
                            p[i] = around(c.add(0, 0.02, 0), arm * Math.PI / 3 + k * 2.6 + t * 5, r * k);
                        }
                        tail(p, 0.09f, rgb, fade);
                    }
                    circle(c, r, 0.02f, rgb, fade, 0);
                }
                case 7 -> {
                    ground("textures/fx/runes.png", c, r, t * 1.6, alpha(fade, rgb));
                    ground("textures/fx/runes.png", c.add(0, 0.004, 0), r * 0.55, -t * 2.5, alpha(fade * 0.7f, rgb));
                }
                case 8 -> {
                    ground("textures/fx/mandala.png", c, r, t * 1.2, alpha(fade, rgb));
                    ground("textures/fx/mandala.png", c.add(0, 0.006, 0), r * 0.6, -t * 2, alpha(fade * 0.8f, 0xFFFFFF));
                }
                case 9 -> {
                    for (int k = 0; k < 4; k++) {
                        double phase = t * 1.6 - k * 0.18;
                        if (phase > 0 && phase < 1) circle(c, max * phase, 0.022f, rgb, (float) (1 - phase), 0);
                    }
                }
                case 10 -> {
                    for (int ring = 0; ring < 3; ring++) {
                        double size = r * (1 - ring * 0.27), spin = t * (ring % 2 == 0 ? 2 : -2);
                        for (int i = 0; i < 6; i++) {
                            Vec3d from = around(c, spin + i * Math.PI / 3, size), to = around(c, spin + (i + 1) * Math.PI / 3, size);
                            beam(from, to, 0.016f, rgb, fade);
                        }
                    }
                }
                default -> circle(c, r, 0.035f, rgb, fade, 0);
            }
        }
    }

    /** Texture lying flat on the ground, turned by the given angle. */
    static void ground(String texture, Vec3d c, double half, double angle, int color) {
        VertexConsumer out = buffers.getBuffer(RenderLayer.getGuiTextured(Identifier.of("astrix", texture)));
        float[][] uv = {{0, 0}, {0, 1}, {1, 1}, {1, 0}};
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < 4; i++) {
                int k = pass == 0 ? i : 3 - i;
                Vec3d p = around(c, angle - Math.PI * 0.75 - k * Math.PI / 2, half * 1.414);
                out.vertex(m, (float) (p.x - camera.x), (float) (p.y - camera.y), (float) (p.z - camera.z))
                        .texture(uv[k][0], uv[k][1]).color(color);
            }
        }
    }

    /** Where the player was "lag" ticks ago, smoothly interpolated. */
    private static Vec3d past(Vec3d[] path, double lag) {
        int i = (int) Math.max(0, Math.min(path.length - 2, lag));
        return path[i].lerp(path[i + 1], Math.max(0, Math.min(1, lag - i)));
    }

    private static long mothLife() {
        return (long) (1400 + Features.value("trails", 1) * 3200);
    }

    private static void butterflies(int rgb) {
        long now = System.currentTimeMillis(), life = mothLife();
        for (Star s : moths) {
            double age = (now - s.time) / (double) life;
            if (age >= 1) continue;
            float a = (float) Math.min(1, Math.min(age * 6, (1 - age) * 2.5));
            double t = (now - s.time) / 1000.0, turn = s.seed * Math.PI * 2 + Math.sin(t * 1.4 + s.seed * 9) * 0.8;
            Vec3d at = s.pos.add(Math.sin(t * 1.7 + s.seed * 11) * 0.25, age * 0.7 + Math.sin(t * 3 + s.seed * 7) * 0.12,
                    Math.cos(t * 1.3 + s.seed * 5) * 0.25);
            float size = (0.09f + Features.value("trails", 0) * 0.14f) * (0.7f + s.seed * 0.6f) * (0.5f + 0.5f * a);
            butterfly(at, size, turn, t * 15 + s.seed * 9, rgb, a);
        }
    }

    /** Swords that stay next to the player for as long as the effect is on. */
    private static void swords(int rgb) {
        if (mc.player.isInvisible()) return;
        float delta = mc.getRenderTickCounter().getTickDelta(false);
        Vec3d me = mc.player.getLerpedPos(delta);
        float want = mc.player.getYaw(delta);
        long now = System.currentTimeMillis();
        // Only the turning is smoothed, so the swords can never fall behind or get lost
        if (Float.isNaN(swordYaw) || now - swordFrame > 500) swordYaw = want;
        else swordYaw += net.minecraft.util.math.MathHelper.wrapDegrees(want - swordYaw) * (float) (1 - Math.exp(-(now - swordFrame) / 140.0));
        swordFrame = now;
        double yaw = Math.toRadians(swordYaw);
        Vec3d back = new Vec3d(Math.sin(yaw), 0, -Math.cos(yaw)), right = new Vec3d(-Math.cos(yaw), 0, -Math.sin(yaw));
        float[] v = new float[6];
        for (int i = 0; i < 6; i++) v[i] = Config.num("swords." + i, SWORD_DEFAULTS[i]);
        float length = 0.45f + v[0] * 1.1f;
        double far = 0.6 + v[1] * 1.4, high = 0.4 + v[2] * 1.4, bob = v[3] * 0.25;
        int count = 1 + Math.round(v[4] * 8);
        int mode = Features.style("swordSide");
        double time = now % 1000000 / 1000.0;
        for (int i = 0; i < count; i++) {
            int place = mode == 0 ? i % 3 : mode == 1 ? 2 : mode == 2 ? 0 : 1;
            int rank = mode == 0 ? i / 3 : i;
            int total = mode == 0 ? (count - place + 2) / 3 : count;
            double spread = (rank - (total - 1) / 2.0) * (length * 0.45);
            Vec3d offset = place == 2 ? back.multiply(far).add(right.multiply(spread))
                    : right.multiply(place == 0 ? far : -far).add(back.multiply(spread));
            Vec3d at = me.add(offset).add(0, high + Math.sin(time * 2.2 + i * 1.7) * bob, 0);
            sword(at, length, Math.sin(time * 1.5 + i * 2.1) * 0.08, rgb, v[5]);
        }
    }

    /** Comets that fly after the player, also while standing. */
    private static void followers(int rgb, int style) {
        if (history.size() < 2) return;
        float delta = mc.getRenderTickCounter().getTickDelta(false);
        Vec3d[] path = new Vec3d[history.size() + 1];
        path[0] = mc.player.getLerpedPos(delta);
        int n = 1;
        for (Vec3d p : history) path[n++] = p;
        int count = 2 + Math.round(Features.value("trails", 4) * 12);
        float scale = 0.6f + Features.value("trails", 0) * 0.9f;
        double height = 0.4 + Features.value("trails", 2) * 1.4;
        double time = System.currentTimeMillis() % 1000000 / 1000.0;
        double yaw = Math.toRadians(mc.player.getYaw(delta));
        Vec3d back = new Vec3d(Math.sin(yaw), 0, -Math.cos(yaw));
        for (int i = 0; i < count; i++) {
            float[] s = SEEDS[200 + i];
            Vec3d[] p = new Vec3d[18];
            for (int k = 0; k < p.length; k++) {
                double then = time - k * 0.035;
                double a = then * (2.2 + s[0] * 1.4) + i * 2.4;
                Vec3d at = past(path, 3 + i * 2.5 + k * 0.5);
                p[k] = at.add(back.multiply(0.5)).add(Math.cos(a) * (0.5 + s[1] * 0.5),
                        height + Math.sin(a * 1.3 + i) * 0.45, Math.sin(a) * (0.5 + s[1] * 0.5));
            }
            comet(p, 0.11f * scale, rgb, 1f);
        }
    }

    private static void butterfly(Vec3d at, float size, double yaw, double beat, int rgb, float a) {
        Vec3d forward = new Vec3d(-Math.sin(yaw), 0.15, Math.cos(yaw)), side = new Vec3d(-Math.cos(yaw), 0, -Math.sin(yaw));
        double flap = 0.25 + Math.sin(beat) * 0.95;
        for (int s = -1; s <= 1; s += 2) {
            Vec3d out = side.multiply(s * Math.cos(flap) * size).add(0, Math.sin(flap) * size, 0);
            Vec3d front = at.add(forward.multiply(size)), rear = at.add(forward.multiply(-size));
            textured("butterfly", new Vec3d[]{front, front.add(out), rear.add(out), rear},
                    new float[]{0, 1, 1, 0}, new float[]{0, 0, 1, 1}, alpha(a, rgb));
        }
        line(at.add(forward.multiply(size * 0.55)), at.add(forward.multiply(-size * 0.6)), size * 0.12f, alpha(a, 0x17131F));
        sprite("glow", at, size * 1.8f, alpha(0.25f * a, rgb));
    }

    /** A sword hanging point down, turned towards the camera. */
    private static void sword(Vec3d at, float length, double tilt, int rgb, float shine) {
        Vec3d flat = new Vec3d(right.x, 0, right.z).normalize();
        Vec3d along = new Vec3d(0, Math.cos(tilt), 0).add(flat.multiply(Math.sin(tilt)));
        Vec3d across = flat.multiply(Math.cos(tilt)).add(0, -Math.sin(tilt), 0).multiply(length / 8);
        Vec3d top = at.add(along.multiply(length / 2)), bottom = at.add(along.multiply(-length / 2));
        int r = 255 - (255 - (rgb >> 16 & 255)) * 4 / 5, g = 255 - (255 - (rgb >> 8 & 255)) * 4 / 5, b = 255 - (255 - (rgb & 255)) * 4 / 5;
        textured("sword", new Vec3d[]{top.subtract(across), top.add(across), bottom.add(across), bottom.subtract(across)},
                new float[]{0, 1, 1, 0}, new float[]{0, 0, 1, 1}, 0xFF000000 | r << 16 | g << 8 | b);
        sprite("glow", at, length * 0.55f, alpha(shine * 0.6f, rgb));
    }

    /** A see-through flower that opens and fades, inside a wavy ring. */
    private static void lotus(Vec3d c, double r, double t, int rgb, float fade) {
        double open = 1 - Math.pow(1 - Math.min(1, t * 1.8), 3);
        for (int layer = 0; layer < 3; layer++) {
            int petals = 8 - layer;
            double length = r * (1 - layer * 0.27) * (0.35 + 0.65 * open), lift = length * (0.12 + layer * 0.28);
            for (int p = 0; p < petals; p++) {
                double a = Math.PI * 2 * p / petals + layer * 0.45 + t * 0.6;
                Vec3d[] left = new Vec3d[9], right = new Vec3d[9], middle = new Vec3d[9];
                for (int i = 0; i < 9; i++) {
                    double u = i / 8.0, wide = Math.sin(Math.PI * Math.pow(u, 0.8)) * 0.34 / Math.max(0.3, u + 0.15);
                    Vec3d at = around(c, a, length * u).add(0, 0.02 + layer * 0.015 + lift * u * u, 0);
                    middle[i] = at;
                    left[i] = around(at, a + Math.PI / 2, length * u * wide);
                    right[i] = around(at, a - Math.PI / 2, length * u * wide);
                }
                int edge = alpha(fade * 0.6f, rgb), heart = alpha(fade * 0.18f, 0xFFFFFF);
                for (int i = 0; i < 8; i++) {
                    glow(middle[i], heart, left[i], edge, left[i + 1], edge, middle[i + 1], heart);
                    glow(middle[i], heart, right[i], edge, right[i + 1], edge, middle[i + 1], heart);
                    line(left[i], left[i + 1], 0.006f, alpha(fade * 0.8f, 0xFFFFFF));
                    line(right[i], right[i + 1], 0.006f, alpha(fade * 0.8f, 0xFFFFFF));
                }
            }
        }
        sprite("glow", c.add(0, 0.15, 0), (float) (r * 0.25), alpha(fade, 0xFFFFFF));
        Vec3d previous = null;
        for (int i = 0; i <= 96; i++) {
            double a = Math.PI * 2 * i / 96;
            Vec3d p = around(c, a, r * (1.08 + 0.07 * Math.sin(a * 9 + t * 6))).add(0, 0.015, 0);
            if (previous != null) beam(previous, p, 0.012f, rgb, fade * 0.7f);
            previous = p;
        }
    }

    /** A six-armed snowflake with side branches. */
    private static void frost(Vec3d c, double r, int rgb, float fade) {
        Vec3d base = c.add(0, 0.02, 0);
        for (int arm = 0; arm < 6; arm++) {
            double a = arm * Math.PI / 3;
            beam(base, around(base, a, r), 0.03f, rgb, fade);
            line(base, around(base, a, r), 0.012f, alpha(fade, 0xFFFFFF));
            for (int twig = 1; twig <= 4; twig++) {
                Vec3d from = around(base, a, r * (0.18 + twig * 0.17));
                double length = r * (0.3 - twig * 0.045);
                for (int side = -1; side <= 1; side += 2) {
                    Vec3d end = around(from, a + side * 0.85, length);
                    beam(from, end, 0.018f, rgb, fade * 0.9f);
                    Vec3d half = from.lerp(end, 0.55);
                    beam(half, around(half, a, length * 0.35), 0.01f, rgb, fade * 0.7f);
                }
            }
            beam(around(base, a, r * 0.2), around(base, a + Math.PI / 3, r * 0.2), 0.014f, rgb, fade);
        }
        for (int i = 0; i < 48; i++) {
            double a = Math.PI * 2 * i / 48, b = Math.PI * 2 * (i + 1) / 48;
            int none = alpha(0f, rgb), soft = alpha(fade * 0.22f, rgb);
            glow(base, soft, around(base, a, r), none, around(base, b, r), none, base, soft);
        }
    }

    /** "Свет": one thick flowing ribbon from the back. "Дым": several thin streams with sparks. */
    private static void streams(int rgb, boolean smoke) {
        if (trail.size() < 3) return;
        long now = System.currentTimeMillis();
        long life = (long) (250 + Features.value("trails", 1) * 2000);
        double thick = 0.05 + Features.value("trails", 0) * 0.22;
        double height = 0.3 + Features.value("trails", 2) * 1.0;
        Mark[] marks = trail.toArray(new Mark[0]);
        int count = smoke ? 5 : 3;
        for (int strand = 0; strand < count; strand++) {
            Vec3d previous = null;
            float before = 0;
            for (int i = 0; i < marks.length; i++) {
                float left = Math.max(0, 1 - (now - marks[i].time) / (float) life);
                Vec3d way = marks[Math.max(0, i - 1)].pos.subtract(marks[Math.min(marks.length - 1, i + 1)].pos);
                Vec3d side = new Vec3d(-way.z, 0, way.x);
                side = side.lengthSquared() < 1.0e-8 ? Vec3d.ZERO : side.normalize();
                double wave = Math.sin(marks[i].time / 130.0 + strand * 2.3) * (1 - left);
                double off = smoke ? (strand - 2) * thick * 0.9 + wave * 0.12 : wave * (strand - 1) * 0.3;
                Vec3d p = marks[i].pos.add(side.multiply(off))
                        .add(0, smoke ? 0.12 + Math.abs(strand - 2) * 0.03 : height + wave * (strand - 1) * 0.15, 0);
                if (previous != null) {
                    double w = smoke ? thick * 0.35 : thick * (strand == 0 ? 1.0 : 0.3);
                    beam(previous, p, (float) (w * before), (float) (w * left), rgb, before, left);
                    if (smoke || strand == 0) {
                        line(previous, p, (float) (w * 0.45 * left), alpha(left, 0xFFFFFF));
                    }
                    if (i % 4 == 0 && strand == 1) {
                        double drift = 1 - left;
                        sprite("glow", p.add(side.multiply(Math.sin(marks[i].time) * 0.3 * drift)).add(0, drift * 0.5, 0),
                                0.045f, alpha(left, 0xFFFFFF));
                    }
                }
                previous = p;
                before = left;
            }
        }
    }

    /** Jagged flickering bolts left lying on the ground along the way. */
    private static void bolts(int rgb) {
        long now = System.currentTimeMillis();
        long life = (long) (600 + Features.value("trails", 1) * 2400);
        double spread = 0.3 + Features.value("trails", 0) * 1.3;
        int each = 1 + Math.round(Features.value("trails", 4) * 3);
        int n = 0;
        for (Mark mark : trail) {
            if (n++ % 3 != 0) continue;
            float left = Math.max(0, 1 - (now - mark.time) / (float) life);
            if (left <= 0) continue;
            for (int bolt = 0; bolt < each; bolt++) {
                int seed = (int) Math.floorMod(mark.time * 31 + bolt * 977 + now / 90, 3900L);
                double a = SEEDS[seed][0] * Math.PI * 2;
                Vec3d from = mark.pos.add((SEEDS[seed][1] - 0.5) * spread, 0.04, (SEEDS[seed][2] - 0.5) * spread);
                for (int step = 0; step < 4; step++) {
                    float[] s = SEEDS[seed + step + 1];
                    Vec3d to = around(from, a + (s[0] - 0.5) * 2.2, 0.08 + s[1] * 0.18);
                    beam(from, to, 0.022f, rgb, left);
                    line(from, to, 0.007f, alpha(left, 0xFFFFFF));
                    from = to;
                }
            }
        }
    }

    private static void trails(int rgb) {
        // Hidden in first person, seen with F5
        if (mc.options.getPerspective().isFirstPerson()) return;
        int style = Features.style("trails");
        if (style == 5) {
            butterflies(rgb);
            return;
        }
        if (style == 6) {
            swords(rgb);
            return;
        }
        if (style >= 7) {
            if (style == 8) bolts(rgb);
            else streams(rgb, style == 9);
            return;
        }
        if (style == 2) {
            followers(rgb, style);
            return;
        }
        if (mc.options.getPerspective().isFirstPerson() && trail.size() < 2) return;
        double width = 0.05 + Features.value("trails", 0) * 0.7;
        long life = (long) (250 + Features.value("trails", 1) * 2000);
        double height = Features.value("trails", 2) * 1.6;
        float soft = Features.value("trails", 3);
        long now = System.currentTimeMillis();
        if (style == 1 || style == 3) {
            float shine = Features.value("trails", 5);
            for (Star s : stars) {
                float age = Math.min(1, (now - s.time) / (life * 2f));
                float fade = Math.min(1, age * 8) * (1 - age);
                float size = (float) (0.06 + width * 0.08) * (0.6f + s.seed * 0.8f);
                Vec3d at = s.pos.add(0, age * 0.15, 0);
                if (style == 1) {
                    fiveStar(at, size * 1.5f, now / 500.0 + s.seed * 9, rgb, fade);
                } else {
                    // Crisp round dots without rays
                    disc(at, size * 0.55, alpha(fade, s.seed > 0.75f ? 0xFFFFFF : rgb), alpha(fade, rgb));
                    halo(at, size * 0.55, size * (0.8 + shine * 1.6), alpha(fade * shine * 0.6f, rgb), rgb);
                }
            }
            return;
        }
        Mark previous = null;
        int i = 0;
        for (Mark p : trail) {
            float fade = Math.max(0, 1 - (now - p.time) / (float) life);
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

    static Vec3d facing(Vec3d c, double angle, double radius) {
        double x = Math.cos(angle) * radius, y = Math.sin(angle) * radius;
        return c.add(right.x * x + up.x * y, right.y * x + up.y * y, right.z * x + up.z * y);
    }

    private static double wrap(double value, double center, double span) {
        return center + (((value - center) % span) + span * 1.5) % span - span / 2;
    }

    private static void particles(int rgb, double time) {
        int count = 20 + (int) (Features.value("particles", 0) * 1400);
        float size = 0.02f + Features.value("particles", 1) * 0.12f;
        int style = Features.style("particles");
        for (int i = 0; i < count; i++) {
            float[] s = SEEDS[i];
            double x = wrap(s[0] * 32 + Math.sin(time * 0.3 + s[3] * 9), camera.x, 32);
            double y = wrap(s[1] * 16 + time * (style == 2 ? 0.4 : 0.08), camera.y, 16);
            double z = wrap(s[2] * 32 + Math.cos(time * 0.25 + s[3] * 7), camera.z, 32);
            float blink = 0.5f + 0.5f * (float) Math.sin(time * 2 + s[3] * 20);
            Vec3d p = new Vec3d(x, y, z);
            if (style == 1) twinkle(p, size * 1.4f, alpha(blink, rgb));
            else {
                float a = style == 2 ? 0.35f : blink;
                disc(p, size * (style == 2 ? 0.7 : 0.3), alpha(a, rgb), alpha(a * 0.5f, rgb));
                halo(p, size * (style == 2 ? 0.7 : 0.3), size * (style == 2 ? 0.9 : 1.0), alpha(a * 0.4f, rgb), rgb);
            }
        }
        // Extra stars, spread wide around the player
        int sky = (int) (Features.value("particles", 2) * 3000);
        for (int i = 0; i < sky; i++) {
            float[] s = SEEDS[3999 - i];
            Vec3d p = new Vec3d(wrap(s[0] * 60, camera.x, 60), wrap(s[1] * 34, camera.y + 6, 34), wrap(s[2] * 60, camera.z, 60));
            if (p.squaredDistanceTo(camera) < 9) continue;
            float blink = 0.45f + 0.55f * (float) Math.abs(Math.sin(time * (0.6 + s[3]) + s[0] * 40));
            twinkle(p, 0.04f + s[3] * s[3] * 0.13f, alpha(blink, s[3] > 0.7f ? rgb : 0xFFFFFF));
        }
        comets(rgb, time, size);
    }

    private static void comets(int rgb, double time, float size) {
        int count = (int) (Features.value("particles", 3) * 80);
        double speed = 0.3 + Features.value("particles", 4) * 1.6;
        int kind = Features.style("comet");
        Vec3d me = mc.player.getLerpedPos(mc.getRenderTickCounter().getTickDelta(false)).add(0, 1, 0);
        float head = 0.05f + size * 0.7f;
        for (int i = 0; i < count; i++) {
            float[] s = SEEDS[1600 + i];
            int type = kind == 0 ? i % 4 : kind - 1;
            Vec3d[] p = new Vec3d[18];
            float strength = 1f;
            double phase = (time * speed * (0.12 + s[3] * 0.1) + s[0]) % 1;
            for (int k = 0; k < p.length; k++) {
                double lag = k * 0.04;
                if (type == 0) {
                    // Drifting points with a short tail
                    double t = (time - lag) * speed + s[0] * 40;
                    p[k] = new Vec3d(wrap(s[1] * 24 + Math.sin(t * 0.7) * 1.6, camera.x, 24),
                            me.y + s[2] * 5 - 1 + Math.sin(t * 1.1 + i) * 0.8,
                            wrap(s[3] * 24 + Math.cos(t * 0.6) * 1.6, camera.z, 24));
                } else if (type == 1) {
                    // Passing by in a straight line
                    double angle = s[1] * Math.PI * 2, miss = (s[2] - 0.5) * 16, f = (phase - k * 0.006) * 40 - 20;
                    p[k] = me.add(Math.cos(angle) * f - Math.sin(angle) * miss, s[3] * 7 - 1,
                            Math.sin(angle) * f + Math.cos(angle) * miss);
                } else if (type == 2) {
                    // Circling around the player on tilted orbits
                    double a = (time - lag) * speed * (1.2 + s[1]) + s[0] * 7, radius = 1.6 + s[2] * 3;
                    p[k] = me.add(Math.cos(a) * radius, Math.sin(a + s[3] * 6) * radius * (s[3] - 0.5), Math.sin(a) * radius);
                } else {
                    // Falling from the sky
                    double f = phase - k * 0.008;
                    p[k] = me.add((s[1] - 0.5) * 36 + f * 10, 18 - f * 22, (s[2] - 0.5) * 36 + f * 5);
                }
            }
            if (type == 1 || type == 3) strength = (float) Math.min(1, Math.sin(Math.PI * phase) * 3);
            comet(p, head * (type == 0 ? 0.6f : 1f), i % 3 == 0 ? 0xFFFFFF : rgb, strength);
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
