package com.astrix;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.WeakHashMap;

/** A killed mob or player grows wings, looks around and flies up into the sky. */
public final class KillFx {
    private static final double LENGTH = 5.8;
    private static final int BURN = 11, SINGULARITY = 12;

    private static final class Ghost {
        final LivingEntity entity;
        final Vec3d origin;
        final float yaw;
        final long born;
        final int kind;
        /** The model frozen at death, for effects that cut or break it. */
        List<Piece> model;

        Ghost(LivingEntity entity, Vec3d origin, float yaw, long born, int kind) {
            this.entity = entity;
            this.origin = origin;
            this.yaw = yaw;
            this.born = born;
            this.kind = kind;
        }
    }

    private static final List<Ghost> ghosts = new ArrayList<>();
    private static final Set<Entity> dead = Collections.newSetFromMap(new WeakHashMap<>());
    private static final Random chance = new Random();

    public static boolean hidden(Entity e) {
        return dead.contains(e) && e instanceof LivingEntity l && (l.getHealth() <= 0 || l.isRemoved());
    }

    static void tick(MinecraftClient client) {
        if (!Config.flag("killEffect")) {
            ghosts.clear();
            dead.clear();
            return;
        }
        long now = System.currentTimeMillis();
        for (Entity e : client.world.getEntities()) {
            if (!(e instanceof LivingEntity l) || e == client.player || e instanceof ArmorStandEntity) continue;
            if (l.getHealth() > 0 && l.deathTime == 0) {
                dead.remove(e);
                continue;
            }
            if (dead.contains(e) || e.isInvisible() || e.squaredDistanceTo(client.player) > 2304) continue;
            Long hit = Combat.struck.get(e);
            if (Features.style("killWho") == 0 && (hit == null || now - hit > 10000)) continue;
            int kind = Features.style("killEffect");
            // The list no longer has the seal (old number 6)
            if (kind >= 6) kind++;
            if (kind == 3) {
                kind = chance.nextInt(11);
                if (kind == 3) kind = 10;
                else if (kind == 6) kind = 9;
                else if (kind == 9) kind = BURN;
                else if (kind == 10) kind = SINGULARITY;
            }
            dead.add(e);
            ghosts.add(new Ghost(l, e.getPos(), l.bodyYaw, now, kind));
        }
    }

    private static VertexConsumerProvider consumers() {
        return MinecraftClient.getInstance().getBufferBuilders().getEntityVertexConsumers();
    }

    private static double ease(double v) {
        v = Math.max(0, Math.min(1, v));
        return v * v * (3 - 2 * v);
    }

    /** Head turn in degrees: left, then right, then straight again. */
    private static float look(double t) {
        return (float) (-60 * ease((t - 1.7) / 0.4) + 120 * ease((t - 2.4) / 0.5) - 60 * ease((t - 3.1) / 0.3));
    }

    static void render(WorldRenderContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (ghosts.isEmpty() || mc.world == null || ctx.matrixStack() == null) return;
        WorldFx.begin(ctx);
        long now = System.currentTimeMillis();
        double slow = 0.6 + Features.value("killEffect", 1) * 0.8;
        ghosts.removeIf(g -> (now - g.born) / 1000.0 / slow > LENGTH || g.entity.getWorld() != mc.world);
        Config.use("killEffect");
        for (Ghost g : ghosts) draw(mc, ctx, g, (now - g.born) / 1000.0 / slow);
        // Drawn after water, so nothing behind it gets cut out
        WorldFx.flush();
        Config.use(null);
    }

    private static void draw(MinecraftClient mc, WorldRenderContext ctx, Ghost g, double t) {
        if (g.kind > 3) {
            special(mc, ctx, g, t);
            return;
        }
        LivingEntity e = g.entity;
        // Lift off, look left and right, then a fast flight up that slows down high above
        double climb = Math.max(0, Math.min(1, (t - 3.4) / 2.2));
        double y = 1.3 * ease((t - 0.6) / 1.0) + Math.sin(t * 5) * 0.05 * ease(t - 1) + 17 * (1 - Math.pow(1 - climb, 3));
        float alpha = (float) (1 - ease((t - 4.8) / 0.8));
        float shrink = 0.35f + 0.65f * alpha;
        Vec3d pos = g.origin.add(0, y, 0);
        float headYaw = g.yaw + look(t);

        model(mc, consumers(), ctx.matrixStack(), ctx.camera().getPos(), e, pos, g.yaw, headYaw, shrink, ctx.tickCounter().getTickDelta(false));

        boolean angel = g.kind == 0;
        float height = e.getHeight() * shrink, width = e.getWidth() * shrink;
        boolean upright = e instanceof PlayerEntity || e.getHeight() > e.getWidth() * 2.4f;
        double body = Math.toRadians(g.yaw), turn = Math.toRadians(headYaw);
        Vec3d forward = new Vec3d(-Math.sin(body), 0, Math.cos(body));
        Vec3d side = new Vec3d(-Math.cos(body), 0, -Math.sin(body));

        Vec3d back = pos.add(forward.multiply(upright ? -0.19 * shrink : 0)).add(0, height * (upright ? 0.68 : 0.82), 0);
        double span = Math.max(1.0, Math.max(height, width) * (0.55 + Features.value("killEffect", 0) * 0.8));
        double open = ease(t / 1.0);
        double flap = climb > 0 ? Math.sin(t * 13) * 0.45 : Math.sin(t * 5.5) * 0.24;
        for (int s = -1; s <= 1; s += 2) {
            Frame f = new Frame(back.add(side.multiply(s * 0.06)), side.multiply(s), forward.multiply(-1), span, open, flap);
            if (g.kind == 2) membraneWing(f, alpha);
            else featherWing(f, angel ? 0xFFFFFF : 0x2C2633, alpha);
        }

        // The head of a four-legged animal is in front of its body
        Vec3d crown = pos.add(forward.multiply(upright ? 0 : width * 0.72)).add(0, height * (upright ? 1.0 : 1.03), 0);
        Vec3d look = new Vec3d(-Math.sin(turn), 0, Math.cos(turn));
        Vec3d across = new Vec3d(-Math.cos(turn), 0, -Math.sin(turn));
        double head = Math.max(0.18, Math.min(0.3, width * 0.4));
        if (angel) halo(crown.add(0, 0.24 + Math.sin(t * 3) * 0.025, 0), head * 1.15, alpha * (float) open);
        else {
            for (int s = -1; s <= 1; s += 2) horn(crown.add(across.multiply(s * head * 0.7)).add(0, -0.06, 0), across.multiply(s), look,
                    open * shrink, alpha);
        }

        // Golden sparks for angels, embers for demons
        for (int i = 0; i < 26; i++) {
            double life = (t * 0.8 + i * 0.137) % 1;
            double a = i * 2.4 + t;
            Vec3d p = pos.add(Math.cos(a) * (0.4 + i % 5 * 0.14), height * 0.9 - life * (1.2 + climb * 5), Math.sin(a) * (0.4 + i % 4 * 0.16));
            WorldFx.sprite("glow", p, 0.06f, WorldFx.alpha(alpha * (float) (1 - life) * (float) open,
                    angel ? 0xFFE9A8 : 0xFF3A22));
        }
    }

    /** The real model of the victim, standing straight, with its head turning. */
    private static void model(MinecraftClient mc, VertexConsumerProvider consumers, MatrixStack matrices, Vec3d camera,
                              LivingEntity e, Vec3d pos, float bodyYaw, float headYaw, float scale, float delta) {
        float oldHead = e.headYaw, oldPrevHead = e.prevHeadYaw, oldBody = e.bodyYaw, oldPrevBody = e.prevBodyYaw;
        float oldYaw = e.getYaw(), oldPrevYaw = e.prevYaw, oldPitch = e.getPitch(), oldPrevPitch = e.prevPitch;
        int oldDeath = e.deathTime, oldHurt = e.hurtTime;
        EntityPose oldPose = e.getPose();
        e.headYaw = e.prevHeadYaw = headYaw;
        e.bodyYaw = e.prevBodyYaw = e.prevYaw = bodyYaw;
        e.setYaw(bodyYaw);
        e.setPitch(0);
        e.prevPitch = 0;
        e.deathTime = 0;
        e.hurtTime = 0;
        e.setPose(EntityPose.STANDING);

        matrices.push();
        matrices.translate(pos.x - camera.x, pos.y - camera.y, pos.z - camera.z);
        matrices.scale(scale, scale, scale);
        mc.getEntityRenderDispatcher().render(e, 0, 0, 0, delta, matrices, consumers, 0xF000F0);
        matrices.pop();

        e.headYaw = oldHead;
        e.prevHeadYaw = oldPrevHead;
        e.bodyYaw = oldBody;
        e.prevBodyYaw = oldPrevBody;
        e.setYaw(oldYaw);
        e.prevYaw = oldPrevYaw;
        e.setPitch(oldPitch);
        e.prevPitch = oldPrevPitch;
        e.deathTime = oldDeath;
        e.hurtTime = oldHurt;
        e.setPose(oldPose);
    }

    /** One wing: u goes outward, v up, z back; all in shares of the wing span. */
    private record Frame(Vec3d root, Vec3d out, Vec3d back, double span, double open, double flap) {
        Vec3d at(double u, double v, double z) {
            double reach = 0.3 + 0.7 * open, angle = flap - (1 - open) * 1.1;
            double x = (u * Math.cos(angle) - v * Math.sin(angle)) * reach;
            double y = (u * Math.sin(angle) + v * Math.cos(angle)) * reach;
            double sweep = 0.38 + flap * 0.5;
            double depth = z + Math.abs(x) * Math.sin(sweep) + u * u * 0.1;
            return root.add(out.multiply(x * Math.cos(sweep) * span)).add(0, y * span, 0).add(back.multiply(depth * span));
        }
    }

    private static final double[][] BONE = {{0.04, 0}, {0.30, 0.26}, {0.62, 0.40}, {0.86, 0.34}};
    private static final double[] STOPS = {0, 1 / 3.0, 2 / 3.0, 0.82, 1};
    private static final double[] ANGLE = {-98, -93, -78, -52, -8};
    private static final double[] LENGTHS = {0.30, 0.46, 0.54, 0.70, 0.46};
    /** Feather rows: count, length, width, height above the bone, shade. */
    private static final double[][] ROWS = {{30, 1.0, 0.105, 0, 0.88}, {30, 0.62, 0.105, 0.010, 0.94}, {28, 0.40, 0.090, 0.020, 0.97},
            {26, 0.24, 0.070, 0.032, 1.0}, {30, 0.13, 0.050, 0.040, 1.0}};

    private static double curve(double[] values, double t) {
        for (int i = 1; i < STOPS.length; i++) {
            if (t <= STOPS[i]) return values[i - 1] + (values[i] - values[i - 1]) * (t - STOPS[i - 1]) / (STOPS[i] - STOPS[i - 1]);
        }
        return values[values.length - 1];
    }

    private static void featherWing(Frame f, int tint, float alpha) {
        for (int r = 0; r < ROWS.length; r++) {
            double[] row = ROWS[r];
            int count = (int) row[0];
            for (int i = count - 1; i >= 0; i--) {
                double t = i / (count - 1.0);
                int part = Math.min(2, (int) (t * 3));
                double k = t * 3 - part;
                double u = BONE[part][0] + (BONE[part + 1][0] - BONE[part][0]) * k;
                double v = BONE[part][1] + (BONE[part + 1][1] - BONE[part][1]) * k + row[3];
                double a = Math.toRadians(curve(ANGLE, t)), length = curve(LENGTHS, t) * row[1], half = row[2] / 2;
                double tu = u + Math.cos(a) * length, tv = v + Math.sin(a) * length;
                double nu = -Math.sin(a) * half, nv = Math.cos(a) * half;
                double shade = row[4] * (0.97 + 0.03 * Math.sin(i * 7.3 + r));
                int color = WorldFx.alpha(alpha, scaled(tint, shade));
                // Small feathers cover both faces of the wing
                for (int face = -1; face <= 1; face += 2) {
                    if (r == 0 && face < 0) continue;
                    double z = face * (r * 0.004 + i * 0.00012);
                    WorldFx.textured("feather", new Vec3d[]{f.at(u - nu, v - nv, z), f.at(u + nu, v + nv, z),
                            f.at(tu + nu, tv + nv, z), f.at(tu - nu, tv - nv, z)},
                            new float[]{0, 0, 1, 1}, new float[]{0, 1, 1, 0}, color);
                }
            }
        }
    }

    private static int scaled(int rgb, double k) {
        return (int) ((rgb >> 16 & 255) * k) << 16 | (int) ((rgb >> 8 & 255) * k) << 8 | (int) ((rgb & 255) * k);
    }

    private static final double[] ROOT = {0.04, 0}, ELBOW = {0.28, 0.30}, WRIST = {0.55, 0.45}, HIP = {0.06, -0.30};
    private static final double[][] TIPS = {{1.08, 0.36}, {0.95, -0.10}, {0.68, -0.40}, {0.38, -0.46}};

    private static void skin(Frame f, double[] a, double[] b, double[] c, int color) {
        double[][] p = {a, b, c, c};
        Vec3d[] world = new Vec3d[4];
        float[] u = new float[4], v = new float[4];
        for (int i = 0; i < 4; i++) {
            world[i] = f.at(p[i][0], p[i][1], 0);
            u[i] = (float) (p[i][0] * 0.85);
            v[i] = (float) (0.5 - p[i][1] * 0.85);
        }
        WorldFx.textured("membrane", world, u, v, color);
    }

    /** Bat-like wing: skin stretched between long fingers, with a scalloped edge. */
    private static void membraneWing(Frame f, float alpha) {
        int color = WorldFx.alpha(alpha, 0x4A171C);
        for (int finger = 0; finger < TIPS.length; finger++) {
            double[] from = TIPS[finger], to = finger + 1 < TIPS.length ? TIPS[finger + 1] : HIP;
            double[] previous = from;
            for (int i = 1; i <= 8; i++) {
                double k = i / 8.0, pull = Math.sin(Math.PI * k) * 0.22;
                double x = from[0] + (to[0] - from[0]) * k, y = from[1] + (to[1] - from[1]) * k;
                double[] next = {x + (WRIST[0] - x) * pull, y + (WRIST[1] - y) * pull};
                skin(f, WRIST, previous, next, color);
                previous = next;
            }
        }
        skin(f, WRIST, HIP, ELBOW, color);
        skin(f, ELBOW, HIP, ROOT, color);
        bone(f, ROOT, ELBOW, 0.040, 0.030, alpha);
        bone(f, ELBOW, WRIST, 0.030, 0.022, alpha);
        for (double[] tip : TIPS) bone(f, WRIST, tip, 0.018, 0.002, alpha);
        bone(f, WRIST, new double[]{0.60, 0.62}, 0.016, 0.001, alpha);
    }

    private static void bone(Frame f, double[] a, double[] b, double from, double to, float alpha) {
        tube(f.at(a[0], a[1], 0), f.at(b[0], b[1], 0), from * f.span, to * f.span, 0x241014, alpha);
    }

    /** Shaded round segment between two points. */
    private static void tube(Vec3d a, Vec3d b, double ra, double rb, int rgb, float alpha) {
        Vec3d axis = b.subtract(a).normalize();
        Vec3d x = axis.crossProduct(Math.abs(axis.y) > 0.9 ? new Vec3d(1, 0, 0) : new Vec3d(0, 1, 0)).normalize();
        Vec3d y = axis.crossProduct(x);
        Vec3d light = new Vec3d(0.35, 0.85, 0.4).normalize();
        for (int i = 0; i < 10; i++) {
            double p = Math.PI * 2 * i / 10, q = Math.PI * 2 * (i + 1) / 10;
            Vec3d n = x.multiply(Math.cos(p)).add(y.multiply(Math.sin(p))), m = x.multiply(Math.cos(q)).add(y.multiply(Math.sin(q)));
            int cn = WorldFx.alpha(alpha, scaled(rgb, 0.55 + 0.45 * Math.max(0, n.dotProduct(light))));
            int cm = WorldFx.alpha(alpha, scaled(rgb, 0.55 + 0.45 * Math.max(0, m.dotProduct(light))));
            WorldFx.quad(a.add(n.multiply(ra)), cn, b.add(n.multiply(rb)), cn, b.add(m.multiply(rb)), cm, a.add(m.multiply(ra)), cm);
        }
    }

    /** Curved ridged horn going out, up and a little forward. */
    private static void horn(Vec3d base, Vec3d out, Vec3d forward, double grow, float alpha) {
        Vec3d bend = base.add(out.multiply(0.22 * grow)).add(0, 0.08 * grow, 0);
        Vec3d tip = base.add(out.multiply(0.17 * grow)).add(forward.multiply(0.08 * grow)).add(0, 0.36 * grow, 0);
        Vec3d previous = base;
        for (int i = 1; i <= 14; i++) {
            double k = i / 14.0;
            Vec3d next = base.lerp(bend, k).lerp(bend.lerp(tip, k), k);
            double ridge = i % 2 == 0 ? 1.12 : 0.94;
            tube(previous, next, 0.068 * (1 - (i - 1) / 14.0) * ridge * grow + 0.004, 0.068 * (1 - k) * grow + 0.003,
                    i > 11 ? 0x5A0608 : 0xD0141C, alpha);
            previous = next;
        }
    }

    /** Golden ring with real thickness and a warm light around it. */
    private static void halo(Vec3d c, double r, float alpha) {
        for (int i = 0; i < 40; i++) {
            double a = Math.PI * 2 * i / 40, b = Math.PI * 2 * (i + 1) / 40;
            tube(WorldFx.around(c, a, r), WorldFx.around(c, b, r), 0.032, 0.032, 0xFFD23A, alpha);
            int light = WorldFx.alpha(alpha * 0.45f, 0xFFC830);
            WorldFx.glow(WorldFx.around(c, a, r), light, WorldFx.around(c, b, r), light,
                    WorldFx.around(c, b, r + 0.14), 0xFFC830, WorldFx.around(c, a, r + 0.14), 0xFFC830);
            WorldFx.glow(WorldFx.around(c, a, r), light, WorldFx.around(c, b, r), light,
                    WorldFx.around(c, b, r - 0.12), 0xFFC830, WorldFx.around(c, a, r - 0.12), 0xFFC830);
        }
    }

    // ------------------------------------------------------------------ captured model

    /** One corner of the captured model, relative to the victim's feet. */
    private record Point(Vec3d p, int color, float u, float v, int overlay, int light, float nx, float ny, float nz) {
        Point mix(Point o, double k) {
            return new Point(p.lerp(o.p, k), color, (float) (u + (o.u - u) * k), (float) (v + (o.v - v) * k), overlay, light, nx, ny, nz);
        }
    }

    private record Piece(RenderLayer layer, Point[] q) {
        Vec3d middle() {
            return q[0].p.add(q[1].p).add(q[2].p).add(q[3].p).multiply(0.25);
        }
    }

    /** Collects the quads of an entity instead of drawing them. */
    private static final class Recorder implements VertexConsumer {
        final List<Point> points = new ArrayList<>();
        private float x, y, z, u, v, nx, ny, nz;
        private int color = -1, overlay, light;
        private boolean open;

        @Override
        public VertexConsumer vertex(float px, float py, float pz) {
            x = px;
            y = py;
            z = pz;
            open = true;
            return this;
        }

        @Override
        public VertexConsumer color(int r, int g, int b, int a) {
            color = a << 24 | r << 16 | g << 8 | b;
            return this;
        }

        @Override
        public VertexConsumer texture(float tu, float tv) {
            u = tu;
            v = tv;
            return this;
        }

        @Override
        public VertexConsumer overlay(int a, int b) {
            overlay = a | b << 16;
            return this;
        }

        @Override
        public VertexConsumer light(int a, int b) {
            light = a | b << 16;
            return this;
        }

        @Override
        public VertexConsumer normal(float a, float b, float c) {
            // The normal is always the last part of an entity vertex
            nx = a;
            ny = b;
            nz = c;
            if (open) points.add(new Point(new Vec3d(x, y, z), color, u, v, overlay, light, nx, ny, nz));
            open = false;
            return this;
        }
    }

    /** Renders the victim once and keeps its quads, each split into a fine grid. */
    private static List<Piece> capture(MinecraftClient mc, Ghost g) {
        java.util.Map<RenderLayer, Recorder> recorded = new java.util.LinkedHashMap<>();
        VertexConsumerProvider provider = layer -> {
            String name = layer.toString();
            boolean body = (name.contains("entity") || name.contains("armor")) && !name.contains("shadow") && !name.contains("glint");
            Recorder r = new Recorder();
            return body ? recorded.computeIfAbsent(layer, k -> r) : r;
        };
        model(mc, provider, new MatrixStack(), Vec3d.ZERO, g.entity, Vec3d.ZERO, g.yaw, g.yaw, 1f, 1f);
        List<Piece> pieces = new ArrayList<>();
        recorded.forEach((layer, r) -> {
            for (int i = 0; i + 3 < r.points.size(); i += 4) {
                Point a = r.points.get(i), b = r.points.get(i + 1), c = r.points.get(i + 2), d = r.points.get(i + 3);
                for (int x = 0; x < 2; x++) {
                    for (int y = 0; y < 2; y++) {
                        double x0 = x / 2.0, x1 = (x + 1) / 2.0, y0 = y / 2.0, y1 = (y + 1) / 2.0;
                        pieces.add(new Piece(layer, new Point[]{a.mix(b, x0).mix(d.mix(c, x0), y0), a.mix(b, x1).mix(d.mix(c, x1), y0),
                                a.mix(b, x1).mix(d.mix(c, x1), y1), a.mix(b, x0).mix(d.mix(c, x0), y1)}));
                    }
                }
            }
        });
        return pieces;
    }

    private static void emit(VertexConsumerProvider consumers, Matrix4f m, Vec3d camera, RenderLayer layer, Point[] q, Vec3d[] at,
                             double shade) {
        VertexConsumer out = consumers.getBuffer(layer);
        for (int i = 0; i < 4; i++) {
            Point p = q[i];
            Vector3f v = m.transformPosition(new Vector3f((float) (at[i].x - camera.x), (float) (at[i].y - camera.y),
                    (float) (at[i].z - camera.z)));
            int c = p.color & 0xFF000000 | scaled(p.color & 0xFFFFFF, shade);
            out.vertex(v.x, v.y, v.z, c, p.u, p.v, p.overlay, p.light, p.nx, p.ny, p.nz);
        }
    }

    /** Keeps the part of a quad on one side of a plane through "mid" with normal "n". */
    private static List<Point> clip(Point[] q, Vec3d mid, Vec3d n) {
        List<Point> out = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            Point a = q[i], b = q[(i + 1) % 4];
            double da = a.p.subtract(mid).dotProduct(n), db = b.p.subtract(mid).dotProduct(n);
            if (da >= 0) out.add(a);
            if (da >= 0 != db >= 0) out.add(a.mix(b, da / (da - db)));
        }
        return out;
    }

    private static double seed(int i) {
        double v = Math.sin(i * 127.1 + 11.7) * 43758.5453;
        return v - Math.floor(v);
    }

    private static Vec3d spin(Vec3d p, Vec3d axis, double angle) {
        double c = Math.cos(angle), s = Math.sin(angle);
        return p.multiply(c).add(axis.crossProduct(p).multiply(s)).add(axis.multiply(axis.dotProduct(p) * (1 - c)));
    }

    /**
     * Draws the frozen model moved by "shift" and turned around "mid"; as "dust" goes from 0 to 1
     * the quads crumble one by one into motes.
     */
    private static void part(WorldRenderContext ctx, Ghost g, List<Piece> pieces, Vec3d shift, Vec3d mid, Vec3d axis, double angle,
                             double dust, double shade, Vec3d plane) {
        Matrix4f m = ctx.matrixStack().peek().getPositionMatrix();
        Vec3d camera = ctx.camera().getPos();
        for (int i = 0; i < pieces.size(); i++) {
            Piece piece = pieces.get(i);
            List<Point> shape = plane == null ? List.of(piece.q) : clip(piece.q, mid, plane);
            if (shape.size() < 3) continue;
            double limit = seed(i) * 0.8;
            if (dust > limit) {
                double age = (dust - limit) * 2.2;
                if (age < 1) {
                    Vec3d from = g.origin.add(shift).add(mid).add(spin(piece.middle().subtract(mid), axis, angle));
                    for (int grain = 0; grain < 2; grain++) {
                        int id = i * 5 + grain;
                        double swirl = seed(id) * 6.3 + age * 3;
                        Vec3d p = from.add(Math.cos(swirl) * age * (0.1 + seed(id + 1) * 0.5),
                                age * (seed(id + 2) * 0.9 - 0.15) - age * age * 0.25, Math.sin(swirl) * age * (0.1 + seed(id + 3) * 0.5));
                        speck(p, 0.008 + seed(id + 4) * 0.012, WorldFx.alpha((float) (1 - age), seed(id + 5) > 0.5 ? 0x9C8F80 : 0xC9BCA8));
                    }
                }
                continue;
            }
            for (int k = 1; k + 1 < shape.size(); k += 2) {
                Point[] q = {shape.get(0), shape.get(k), shape.get(k + 1), shape.get(Math.min(k + 2, shape.size() - 1))};
                Vec3d[] at = new Vec3d[4];
                for (int j = 0; j < 4; j++) at[j] = g.origin.add(shift).add(mid).add(spin(q[j].p.subtract(mid), axis, angle));
                emit(consumers(), m, camera, piece.layer, q, at, shade);
            }
        }
    }

    /** A tiny solid grain facing the camera. */
    private static void speck(Vec3d p, double r, int color) {
        WorldFx.quad(WorldFx.facing(p, 0, r), color, WorldFx.facing(p, Math.PI / 2, r), color, WorldFx.facing(p, Math.PI, r), color,
                WorldFx.facing(p, -Math.PI / 2, r), color);
    }

    /** Soft round cloud that dims what is behind it, like real dust. */
    private static void puff(Vec3d p, double r, float alpha, int rgb) {
        int middle = WorldFx.alpha(alpha, rgb), edge = rgb;
        for (int i = 0; i < 18; i++) {
            double a = Math.PI * 2 * i / 18, b = Math.PI * 2 * (i + 1) / 18;
            WorldFx.quad(p, middle, WorldFx.facing(p, a, r), edge, WorldFx.facing(p, b, r), edge, p, middle);
        }
    }

    // ------------------------------------------------------------------ effects

    private static void special(MinecraftClient mc, WorldRenderContext ctx, Ghost g, double t) {
        if (g.model == null) g.model = capture(mc, g);
        double h = g.entity.getHeight();
        Vec3d mid = new Vec3d(0, h / 2, 0), up = new Vec3d(0, 1, 0);
        double body = Math.toRadians(g.yaw);
        Vec3d forward = new Vec3d(-Math.sin(body), 0, Math.cos(body)), side = new Vec3d(-Math.cos(body), 0, -Math.sin(body));
        switch (g.kind) {
            case 4 -> fire(ctx, g, t, h, mid, forward, side);
            case 5 -> water(ctx, g, t, h, mid, forward, side);
            case 7 -> {
                if (t < 0.4) bolt(g.origin, t);
                double dust = ease((t - 0.9) / 2.2);
                part(ctx, g, g.model, Vec3d.ZERO, mid, up, 0, dust, t < 0.12 ? 1 : 0.22, null);
            }
            case 8 -> coffin(ctx, g, t, h, mid, forward, side);
            case 10 -> spirit(g, t, h);
            case BURN -> burning(ctx, g, t, h);
            case SINGULARITY -> singularity(ctx, g, t, h);
            default -> glass(ctx, g, t, h, mid, side);
        }
    }

    /** Molten cracks cover the body, flames lick it, then it falls apart into glowing cubes from the head down. */
    private static void burning(WorldRenderContext ctx, Ghost g, double t, double h) {
        Matrix4f m = ctx.matrixStack().peek().getPositionMatrix();
        Vec3d camera = ctx.camera().getPos();
        double heat = ease(t / 1.2), burn = Math.max(0, Math.min(1, (t - 2.0) / 2.6));
        double wide = g.entity.getWidth();
        for (int i = 0; i < g.model.size(); i++) {
            Piece piece = g.model.get(i);
            Vec3d[] at = new Vec3d[4];
            for (int j = 0; j < 4; j++) at[j] = g.origin.add(piece.q[j].p);
            double height = Math.max(0, Math.min(1, piece.middle().y / h));
            double limit = (1 - height) * 0.75 + seed(i) * 0.12;
            if (burn <= limit) {
                emit(consumers(), m, camera, piece.layer, piece.q, at, 1 - heat * 0.8);
                if (seed(i + 7) < heat * 0.55) {
                    float flicker = (float) (0.65 + 0.35 * Math.sin(t * 9 + i));
                    Vec3d a = at[0].lerp(at[1], seed(i + 1)), b = at[3].lerp(at[2], seed(i + 2));
                    Vec3d bend = a.lerp(b, 0.5).add(at[1].subtract(at[0]).multiply(seed(i + 3) - 0.5));
                    WorldFx.ribbon(new Vec3d[]{a, bend, b}, 0.006f, 0xFF8A20, flicker);
                }
                continue;
            }
            double age = (burn - limit) * 2.4;
            if (age >= 1) continue;
            Vec3d p = g.origin.add(piece.middle()).add(Math.sin(i + age * 5) * age * 0.3, age * (0.5 + seed(i + 4) * 1.6),
                    Math.cos(i * 1.7 + age * 4) * age * 0.3);
            int rgb = age < 0.3 ? 0xFFF2A0 : age < 0.55 ? 0xFFB040 : age < 0.8 ? 0x8A5030 : 0x2A2020;
            speck(p, 0.05 * (1 - age * 0.6), WorldFx.alpha((float) (1 - age * age), rgb));
        }
        float flame = (float) (heat * (1 - ease((burn - 0.7) / 0.3)));
        for (int i = 0; i < 46 && flame > 0.01f; i++) {
            double life = (t * (0.9 + seed(i)) + seed(i + 1)) % 1;
            double a = seed(i + 2) * Math.PI * 2, r = wide * (0.35 + seed(i + 3) * 0.25);
            Vec3d base = g.origin.add(Math.cos(a) * r, seed(i + 4) * h * (1 - burn), Math.sin(a) * r);
            for (int k = 0; k < 4; k++) {
                double up = life * 0.45 + k * 0.07;
                int rgb = k == 0 ? 0xFFD060 : k < 3 ? 0xFF6A10 : 0xA02000;
                WorldFx.sprite("glow", base.add(0, up, 0), (float) ((0.11 - k * 0.022) * (1 - life * 0.5)),
                        WorldFx.alpha(flame * (float) (1 - life), rgb));
            }
        }
        for (int i = 0; i < 30 && t > 1.5; i++) {
            double life = (t * 0.45 + seed(i + 20)) % 1;
            Vec3d p = g.origin.add((seed(i + 21) - 0.5) * 1.2, h * 0.6 + life * 2.2, (seed(i + 22) - 0.5) * 1.2);
            WorldFx.sprite("glow", p, 0.035f, WorldFx.alpha((float) ((1 - life) * (1 - ease((t - 4.8) / 0.8))), 0xFFF6D8));
        }
    }

    /** A black hole opens overhead and draws the victim into itself, head first, stretched and twisted. */
    private static void singularity(WorldRenderContext ctx, Ghost g, double t, double h) {
        Matrix4f m = ctx.matrixStack().peek().getPositionMatrix();
        Vec3d camera = ctx.camera().getPos();
        double open = ease(t / 0.9) * (1 - ease((t - 4.8) / 0.7));
        Vec3d hole = new Vec3d(0, h + 1.25, 0);
        double radius = 0.42 * open;
        for (int i = 0; i < g.model.size(); i++) {
            Piece piece = g.model.get(i);
            Vec3d[] at = new Vec3d[4];
            double most = 0, least = 1;
            for (int j = 0; j < 4; j++) {
                Vec3d p = piece.q[j].p;
                double height = Math.max(0, Math.min(1, p.y / h));
                double pull = Math.max(0, Math.min(1, (t - 0.9 - (1 - height) * 1.1) / 2.1));
                pull = pull * pull * pull;
                most = Math.max(most, pull);
                least = Math.min(least, pull);
                double twist = pull * 6, thin = 1 - Math.sqrt(pull) * 0.85;
                double x = p.x * Math.cos(twist) - p.z * Math.sin(twist), z = p.x * Math.sin(twist) + p.z * Math.cos(twist);
                at[j] = g.origin.add(x * thin, p.y + (hole.y - p.y) * pull, z * thin);
            }
            if (least > 0.995) continue;
            emit(consumers(), m, camera, piece.layer, piece.q, at, 1);
            if (most > 0.02) {
                int tint = WorldFx.alpha((float) Math.min(0.55, most * 1.5), 0xD878F0);
                WorldFx.glow(at[0], tint, at[1], tint, at[2], tint, at[3], tint);
            }
        }
        if (open <= 0.01) return;
        Vec3d c = g.origin.add(hole);
        int black = 0xFF000000;
        for (int i = 0; i < 40; i++) {
            double a = Math.PI * 2 * i / 40, b = Math.PI * 2 * (i + 1) / 40;
            WorldFx.quad(c, black, WorldFx.facing(c, a, radius), black, WorldFx.facing(c, b, radius), black, c, black);
            int rim = WorldFx.alpha((float) open, 0xFFF0FF), fade = 0xC060F0;
            WorldFx.glow(WorldFx.facing(c, a, radius), rim, WorldFx.facing(c, b, radius), rim,
                    WorldFx.facing(c, b, radius * 1.28), fade, WorldFx.facing(c, a, radius * 1.28), fade);
            // Two bright arcs, above and below
            if (Math.abs(Math.sin((a + b) / 2)) > 0.5) {
                int arc = WorldFx.alpha((float) open * 0.75f, 0xE8B0FF);
                WorldFx.glow(WorldFx.facing(c, a, radius * 1.45), arc, WorldFx.facing(c, b, radius * 1.45), arc,
                        WorldFx.facing(c, b, radius * 1.62), fade, WorldFx.facing(c, a, radius * 1.62), fade);
            }
        }
        // Tilted accretion disk
        for (int ring = 0; ring < 7; ring++) {
            Vec3d[] line = new Vec3d[49];
            double r = radius * (1.5 + ring * 0.27);
            for (int i = 0; i <= 48; i++) {
                double a = Math.PI * 2 * i / 48 + t * (2.4 - ring * 0.25);
                double wa = Math.PI * 2 * i / 48;
                line[i] = c.add(Math.cos(wa) * r, Math.cos(wa) * r * 0.14 + Math.sin(a * 3) * 0.008, Math.sin(wa) * r);
            }
            WorldFx.ribbon(line, 0.012f, ring % 2 == 0 ? 0xF0C8FF : 0xA870E0, (float) (open * (1 - ring * 0.11)));
        }
    }

    /** A fighter with the custom skin dashes through the target, which then simply burns up. */
    private static void fire(WorldRenderContext ctx, Ghost g, double t, double h, Vec3d mid, Vec3d forward, Vec3d side) {
        double dash = Math.max(0, Math.min(1, (t - 1.75) / 0.05));
        Vec3d start = g.origin.add(side.multiply(-2.8)), end = g.origin.add(side.multiply(2.8));
        Vec3d feet = start.lerp(end, dash), across = forward.multiply(-1);
        float fade = (float) (Math.min(1, t * 3) * (1 - ease((t - 4.2) / 0.8)));
        if (fade > 0) swordsman(feet, side, across, dash, Math.max(0, Math.min(1, (t - 1.95) / 0.45)), false, fade);
        // Sparks circle his feet while he waits
        for (int i = 0; i < 24 && t < 1.75; i++) {
            double turn = seed(i) * 6.3 + t * (2 + seed(i + 1)), r = 1.3 - 0.7 * ease(t / 1.7) + seed(i + 2) * 0.4;
            speck(start.add(Math.cos(turn) * r, 0.05 + (seed(i + 3) + t * 0.3) % 1 * 0.6, Math.sin(turn) * r), 0.011,
                    WorldFx.alpha((float) ease(t), 0xFF9A30));
        }
        if (t > 1.75 && t < 2.45) {
            float a = (float) (1 - (t - 1.75) / 0.7);
            WorldFx.ribbon(new Vec3d[]{start.add(0, h * 0.62, 0), g.origin.add(mid), end.add(0, h * 0.38, 0)}, 0.012f, 0xFFB050, a);
        }
        if (t < 2.1) {
            part(ctx, g, g.model, Vec3d.ZERO, mid, forward, 0, 0, 1, null);
            return;
        }
        double burn = Math.max(0, Math.min(1, (t - 2.3) / 2.4));
        // Both sides of one plane: together they are the whole body, which stays in place
        Vec3d plane = new Vec3d(0, 1, 0);
        embers(ctx, g, Vec3d.ZERO, mid, forward, 0, burn, plane);
        embers(ctx, g, Vec3d.ZERO, mid, forward, 0, burn, plane.multiply(-1));
        float flame = (float) (Math.min(1, (t - 2.1) * 3) * (1 - ease((burn - 0.6) / 0.4)));
        for (int i = 0; i < 16 && flame > 0.01f; i++) {
            double life = (t * (1.1 + seed(i)) + seed(i + 1)) % 1;
            double a = seed(i + 2) * Math.PI * 2, r = g.entity.getWidth() * 0.55 * seed(i + 3) * (1 - life * 0.6);
            Vec3d p = g.origin.add(Math.cos(a) * r, seed(i + 4) * h * 0.7 + life * 0.8, Math.sin(a) * r);
            int rgb = life < 0.3 ? 0xFFD860 : life < 0.65 ? 0xFF7A18 : 0xB02808;
            WorldFx.sprite("glow", p, (float) (0.2 * (1 - life) + 0.04), WorldFx.alpha(flame * (float) (1 - life), rgb));
        }
    }

    /** The target is cut in two, both halves turn into water, splash down and soak into the ground. */
    private static void water(WorldRenderContext ctx, Ghost g, double t, double h, Vec3d mid, Vec3d forward, Vec3d side) {
        double dash = ease((t - 0.8) / 0.18);
        Vec3d start = g.origin.add(side.multiply(-2.6)), end = g.origin.add(side.multiply(2.6));
        float fade = (float) (Math.min(1, t * 4) * (1 - ease((t - 2.2) / 0.6)));
        if (fade > 0) swordsman(start.lerp(end, dash), side, forward.multiply(-1), dash, Math.max(0, Math.min(1, (t - 1.4) / 0.5)), true, fade);
        if (t > 0.8 && t < 1.7) {
            float a = (float) (1 - (t - 0.8) / 0.9);
            Vec3d from = start.add(0, h * 0.55, 0), to = start.lerp(end, dash).add(0, h * 0.55, 0);
            for (int wave = 0; wave < 3; wave++) {
                Vec3d[] p = new Vec3d[60];
                for (int i = 0; i < p.length; i++) {
                    double k = i / 59.0, swell = Math.sin(Math.PI * k) * (0.3 + wave * 0.14);
                    p[i] = from.lerp(to, k).add(forward.multiply(Math.cos(k * 14 + wave * 2.1 + t * 9) * swell))
                            .add(0, Math.sin(k * 14 + wave * 2.1 + t * 9) * swell, 0);
                }
                WorldFx.ribbon(p, 0.035f - wave * 0.007f, 0x3FB8FF, a);
            }
        }
        if (t < 1.25) {
            part(ctx, g, g.model, Vec3d.ZERO, mid, forward, 0, 0, 1, null);
            return;
        }
        Vec3d normal = new Vec3d(0, 1, 0).add(side.multiply(0.35)).normalize();
        double apart = ease((t - 1.25) / 0.6);
        double melt = Math.max(0, Math.min(1, (t - 1.8) / 2.0));
        liquid(ctx, g, side.multiply(-0.45 * apart).add(0, 0.05 * apart, 0), mid, forward, 0.35 * apart, melt, normal);
        liquid(ctx, g, side.multiply(0.3 * apart), mid, forward, -0.25 * apart, melt, normal.multiply(-1));
        // Puddle grows while the drops land, then soaks away
        double size = ease((t - 2.1) / 1.4) * (1 - ease((t - 4.1) / 1.4));
        if (size > 0.01) {
            Vec3d c = g.origin.add(0, 0.015, 0);
            int centre = WorldFx.alpha(0.7f, 0x1E78D8), rim = WorldFx.alpha(0.25f, 0x6FD0FF);
            for (int i = 0; i < 48; i++) {
                double a = Math.PI * 2 * i / 48, b = Math.PI * 2 * (i + 1) / 48;
                double ra = size * (1.0 + 0.14 * Math.sin(a * 5 + 1)), rb = size * (1.0 + 0.14 * Math.sin(b * 5 + 1));
                WorldFx.quad(c, centre, WorldFx.around(c, a, ra), rim, WorldFx.around(c, b, rb), rim, c, centre);
            }
        }
        // Ripples
        for (int ring = 0; ring < 3; ring++) {
            double k = (t - 2.5 - ring * 0.5) / 0.9;
            if (k <= 0 || k >= 1) continue;
            Vec3d c = g.origin.add(0, 0.03 + ring * 0.002, 0);
            int color = WorldFx.alpha((float) (1 - k) * 0.8f, 0xBFEAFF);
            double r = 0.15 + k * 1.2;
            for (int i = 0; i < 64; i++) {
                double a = Math.PI * 2 * i / 64, b = Math.PI * 2 * (i + 1) / 64;
                WorldFx.quad(WorldFx.around(c, a, r), color, WorldFx.around(c, b, r), color,
                        WorldFx.around(c, b, r + 0.035), color, WorldFx.around(c, a, r + 0.035), color);
            }
        }
    }

    /** One half of the body: quads turn one by one into drops that fall, spread and sink. */
    private static void liquid(WorldRenderContext ctx, Ghost g, Vec3d shift, Vec3d mid, Vec3d axis, double angle, double melt,
                               Vec3d plane) {
        Matrix4f m = ctx.matrixStack().peek().getPositionMatrix();
        Vec3d camera = ctx.camera().getPos(), base = g.origin.add(shift).add(mid);
        for (int i = 0; i < g.model.size(); i++) {
            Piece piece = g.model.get(i);
            List<Point> shape = clip(piece.q, mid, plane);
            if (shape.size() < 3) continue;
            double limit = seed(i) * 0.6;
            if (melt <= limit) {
                for (int k = 1; k + 1 < shape.size(); k += 2) {
                    Point[] q = {shape.get(0), shape.get(k), shape.get(k + 1), shape.get(Math.min(k + 2, shape.size() - 1))};
                    Vec3d[] at = new Vec3d[4];
                    for (int j = 0; j < 4; j++) at[j] = base.add(spin(q[j].p.subtract(mid), axis, angle));
                    emit(consumers(), m, camera, piece.layer, q, at, 1);
                    if (melt > 0) {
                        int tint = WorldFx.alpha((float) Math.min(0.6, melt / Math.max(0.05, limit) * 0.6), 0x2A90F0);
                        WorldFx.glow(at[0], tint, at[1], tint, at[2], tint, at[3], tint);
                    }
                }
                continue;
            }
            double age = (melt - limit) * 2.5;
            if (age >= 1) continue;
            Vec3d from = base.add(spin(piece.middle().subtract(mid), axis, angle));
            double fall = Math.min(1, age * 1.7), spread = Math.max(0, age - 0.55);
            double y = from.y + (g.origin.y + 0.02 - from.y) * fall * fall - ease((age - 0.8) / 0.2) * 0.05;
            for (int grain = 0; grain < 1; grain++) {
                int id = i * 3 + grain;
                double a = seed(id) * Math.PI * 2, r = 0.02 + spread * (0.3 + seed(id + 1));
                Vec3d p = new Vec3d(from.x + Math.cos(a) * r, y + seed(id + 2) * 0.08 * (1 - fall), from.z + Math.sin(a) * r);
                speck(p, 0.024 + seed(id + 3) * 0.025, WorldFx.alpha((float) (0.85 * (1 - age * age)),
                        seed(id + 4) > 0.75 ? 0xC8F0FF : seed(id + 4) > 0.35 ? 0x3FA8FF : 0x1C6CD0));
            }
        }
    }

    /** A half of the body burning into tiny sparks that cool to ash and blow away. */
    private static void embers(WorldRenderContext ctx, Ghost g, Vec3d shift, Vec3d mid, Vec3d axis, double angle, double burn,
                               Vec3d plane) {
        Matrix4f m = ctx.matrixStack().peek().getPositionMatrix();
        Vec3d camera = ctx.camera().getPos(), base = g.origin.add(shift).add(mid);
        for (int i = 0; i < g.model.size(); i++) {
            Piece piece = g.model.get(i);
            List<Point> shape = clip(piece.q, mid, plane);
            if (shape.size() < 3) continue;
            double limit = seed(i) * 0.6;
            if (burn <= limit) {
                // The edge glows orange just before it catches
                boolean hot = burn > 0 && burn > limit - 0.1;
                for (int k = 1; k + 1 < shape.size(); k += 2) {
                    Point[] q = {shape.get(0), shape.get(k), shape.get(k + 1), shape.get(Math.min(k + 2, shape.size() - 1))};
                    Vec3d[] at = new Vec3d[4];
                    for (int j = 0; j < 4; j++) at[j] = base.add(spin(q[j].p.subtract(mid), axis, angle));
                    emit(consumers(), m, camera, piece.layer, q, at, 1);
                    if (hot) {
                        int glow = WorldFx.alpha((float) ((burn - limit + 0.1) * 7), 0xFF6A10);
                        WorldFx.glow(at[0], glow, at[1], glow, at[2], glow, at[3], glow);
                    }
                }
                continue;
            }
            double age = (burn - limit) * 2.5;
            if (age >= 1) continue;
            Vec3d from = base.add(spin(piece.middle().subtract(mid), axis, angle));
            int rgb = age < 0.15 ? 0xFFF2B0 : age < 0.45 ? 0xFF8A1E : age < 0.7 ? 0xC03A10 : 0x4A4442;
            for (int grain = 0; grain < 2; grain++) {
                int id = i * 7 + grain;
                double swirl = seed(id) * 6.3 + age * 6;
                Vec3d p = from.add(Math.cos(swirl) * 0.12 * age + (seed(id + 1) - 0.3) * age * 0.9,
                        age * (0.25 + seed(id + 2) * 1.3), Math.sin(swirl) * 0.12 * age + (seed(id + 3) - 0.5) * age * 0.5);
                double size = (0.009 + seed(id + 4) * 0.014) * (1 - age * 0.5);
                speck(p, size, WorldFx.alpha((float) (1 - age * age), rgb));
            }
        }
    }

    /** Local axes of the swordsman; lengths are in skin pixels. */
    private record Rig(Vec3d feet, Vec3d across, Vec3d ahead) {
        static final double PX = 0.9375 / 16;

        Vec3d at(Vec3d p) {
            return feet.add(across.multiply(p.x * PX)).add(0, p.y * PX, 0).add(ahead.multiply(p.z * PX));
        }
    }

    private static Vec3d turn(Vec3d p, double pitch, double roll) {
        Vec3d r = new Vec3d(p.x * Math.cos(roll) - p.y * Math.sin(roll), p.x * Math.sin(roll) + p.y * Math.cos(roll), p.z);
        return new Vec3d(r.x, r.y * Math.cos(pitch) + r.z * Math.sin(pitch), -r.y * Math.sin(pitch) + r.z * Math.cos(pitch));
    }

    /**
     * One box of a Minecraft player model, textured like a skin: it hangs from "joint" by
     * "from", with size w h d, unfolded at (u, v) of the skin.
     */
    private static void cube(Rig rig, Vec3d joint, double pitch, double roll, Vec3d from, int w, int h, int d, int u, int v,
                             int skin, double grow, int alpha) {
        Vec3d[] c = new Vec3d[8];
        for (int i = 0; i < 8; i++) {
            Vec3d local = from.add((i & 1) == 0 ? -grow : w + grow, (i & 2) == 0 ? -grow : h + grow, (i & 4) == 0 ? -grow : d + grow);
            c[i] = rig.at(joint.add(turn(local, pitch, roll)));
        }
        // Corners: bit 0 is +x (the fighter's right), bit 1 is up, bit 2 is forward
        face(c[7], c[6], c[4], c[5], u + d, v + d, w, h, skin, 1.0, alpha);
        face(c[2], c[3], c[1], c[0], u + 2 * d + w, v + d, w, h, skin, 0.82, alpha);
        face(c[3], c[7], c[5], c[1], u, v + d, d, h, skin, 0.72, alpha);
        face(c[6], c[2], c[0], c[4], u + d + w, v + d, d, h, skin, 0.72, alpha);
        face(c[3], c[2], c[6], c[7], u + d, v, w, d, skin, 1.0, alpha);
        face(c[1], c[0], c[4], c[5], u + d + w, v, w, d, skin, 0.55, alpha);
    }

    private static void face(Vec3d a, Vec3d b, Vec3d c, Vec3d d, int u, int v, int w, int h, int skin, double shade, int alpha) {
        float u0 = (skin * 64 + u) / 128f, u1 = (skin * 64 + u + w) / 128f, v0 = v / 128f, v1 = (v + h) / 128f;
        int k = (int) (255 * shade);
        WorldFx.textured("swordsmen", new Vec3d[]{a, b, c, d}, new float[]{u0, u1, u1, u0}, new float[]{v0, v0, v1, v1},
                alpha << 24 | k << 16 | k << 8 | k);
    }

    /* Joints in skin pixels: x to the fighter's right, y up, z forward. */
    private static final double[][] READY = {
            {0, 8, 0}, {0, 19.5, 1.5}, {0, 27.3, 2.2},       // low crouch: hips, neck, top of head
            {5, 5, 1.8}, {6.2, 0.2, 0},                      // right knee, foot
            {-5, 5, 2.8}, {-6.5, 0.2, 2.5},                  // left knee, foot
            {6, 18, 1.2}, {7.5, 13, 3.5}, {2.5, 13, 7},      // right shoulder, elbow, hand
            {-6, 18, 1.2}, {-4, 13, 5}, {1.5, 14.8, 7.2},    // left arm: both hands on the hilt
            {0.6, 0.78, 0.15}};                              // blade raised up to the side
    private static final double[][] STRUCK = {
            {0, 7.5, 0}, {0.3, 19, 2.5}, {0, 26.8, 3.5},
            {5, 4.5, -4.5}, {8, 0.2, -8.5},
            {-3, 6.2, 6.2}, {-3, 0.2, 6.5},
            {6, 17.5, 1.8}, {11, 18.5, 0.5}, {16, 20, -0.5},
            {-5.5, 17.5, 2.3}, {-7, 12.5, 3}, {-4, 9, 5},
            {0.72, 0.66, -0.2}};

    /** The fighter with the skin: dash 0 is the ready stance, 1 the finished strike. */
    private static void swordsman(Vec3d feet, Vec3d ahead, Vec3d across, double dash, double sheathe, boolean water, float a) {
        Rig rig = new Rig(feet, across, ahead);
        int skin = water ? 1 : 0, alpha = (int) (255 * a);
        double k = ease(dash), mid = Math.sin(Math.PI * dash);
        Vec3d[] j = new Vec3d[READY.length];
        for (int i = 0; i < j.length; i++) {
            j[i] = new Vec3d(READY[i][0], READY[i][1], READY[i][2]).lerp(new Vec3d(STRUCK[i][0], STRUCK[i][1], STRUCK[i][2]), k);
        }
        // Mid-strike the sword passes in front of the body
        j[8] = j[8].add(-3 * mid, 0, 6 * mid);
        j[9] = j[9].add(-8 * mid, 0, 11 * mid);
        Vec3d hips = j[0], neck = j[1], top = j[2];
        for (int side = 1; side >= -1; side -= 2) {
            Vec3d joint = hips.add(2 * side, 0, 0), knee = j[side > 0 ? 3 : 5], foot = j[side > 0 ? 4 : 6];
            int u = side > 0 ? 0 : 16, v = side > 0 ? 16 : 48, ou = 0, ov = side > 0 ? 32 : 48;
            bone(rig, joint, knee, 4, 4, u, v, 0, 6, skin, 0, alpha);
            bone(rig, knee, foot, 4, 4, u, v, 6, 6, skin, 0, alpha);
            bone(rig, joint, knee, 4, 4, ou, ov, 0, 6, skin, 0.25, alpha);
            bone(rig, knee, foot, 4, 4, ou, ov, 6, 6, skin, 0.25, alpha);
        }
        bone(rig, neck, hips, 8, 4, 16, 16, 0, 12, skin, 0.05, alpha);
        bone(rig, neck, hips, 8, 4, 16, 32, 0, 12, skin, 0.3, alpha);
        bone(rig, top, neck, 8, 8, 0, 0, 0, 8, skin, 0, alpha);
        bone(rig, top, neck, 8, 8, 32, 0, 0, 8, skin, 0.5, alpha);
        for (int side = 1; side >= -1; side -= 2) {
            Vec3d shoulder = j[side > 0 ? 7 : 10], elbow = j[side > 0 ? 8 : 11], hand = j[side > 0 ? 9 : 12];
            int u = side > 0 ? 40 : 32, v = side > 0 ? 16 : 48, ou = side > 0 ? 40 : 48, ov = side > 0 ? 32 : 48;
            bone(rig, shoulder, elbow, 4, 4, u, v, 0, 6, skin, 0, alpha);
            bone(rig, elbow, hand, 4, 4, u, v, 6, 6, skin, 0, alpha);
            bone(rig, shoulder, elbow, 4, 4, ou, ov, 0, 6, skin, 0.25, alpha);
            bone(rig, elbow, hand, 4, 4, ou, ov, 6, 6, skin, 0.25, alpha);
        }
        // Scabbard at the left hip and the long blade in the right hand
        tube(rig.at(hips.add(-4.5, 1, 4)), rig.at(hips.add(-5.5, -2.5, -10)), 0.04, 0.03, water ? 0x0E3040 : 0x1A1D33, a);
        Vec3d pointing = j[13].add(-0.6 * mid, 0, 1.2 * mid);
        Vec3d grip = rig.at(j[9]);
        Vec3d aim = rig.at(j[9].add(pointing.multiply(10))).subtract(grip).normalize();
        Vec3d wide = aim.crossProduct(new Vec3d(0.3, 1, 0.3)).normalize().multiply(0.13);
        Vec3d pommel = grip.subtract(aim.multiply(0.25)), tip = grip.add(aim.multiply(1.45));
        WorldFx.textured("sword", new Vec3d[]{pommel.subtract(wide), pommel.add(wide), tip.add(wide), tip.subtract(wide)},
                new float[]{0, 1, 1, 0}, new float[]{0, 0, 1, 1}, alpha << 24 | (water ? 0x9FE8FF : 0xFF6A55));
    }

    /**
     * A box of the skin stretched from one joint down to the next. "row" and "rows" pick the
     * stripe of the limb texture, so that arms and legs can bend at elbow and knee.
     */
    private static void bone(Rig rig, Vec3d from, Vec3d to, int w, int d, int u, int v, int row, int rows,
                             int skin, double grow, int alpha) {
        Vec3d up = from.subtract(to).normalize();
        Vec3d z = new Vec3d(0, 0, 1).subtract(up.multiply(up.z));
        z = z.lengthSquared() < 1.0e-4 ? new Vec3d(0, 1, 0) : z.normalize();
        Vec3d x = up.crossProduct(z);
        double length = from.distanceTo(to);
        Vec3d[] c = new Vec3d[8];
        for (int i = 0; i < 8; i++) {
            c[i] = rig.at(to.add(x.multiply(((i & 1) == 0 ? -1 : 1) * (w / 2.0 + grow)))
                    .add(up.multiply((i & 2) == 0 ? -grow : length + grow))
                    .add(z.multiply(((i & 4) == 0 ? -1 : 1) * (d / 2.0 + grow))));
        }
        int y = v + d + row;
        face(c[7], c[6], c[4], c[5], u + d, y, w, rows, skin, 1.0, alpha);
        face(c[2], c[3], c[1], c[0], u + 2 * d + w, y, w, rows, skin, 0.82, alpha);
        face(c[3], c[7], c[5], c[1], u, y, d, rows, skin, 0.72, alpha);
        face(c[6], c[2], c[0], c[4], u + d + w, y, d, rows, skin, 0.72, alpha);
        face(c[3], c[2], c[6], c[7], u + d, v, w, d, skin, 1.0, alpha);
        face(c[1], c[0], c[4], c[5], u + d + w, v, w, d, skin, 0.55, alpha);
    }

    private static void jagged(Vec3d from, Vec3d to, double spread, int rgb, float a, long roll) {
        Random r = new Random(roll);
        Vec3d[] p = new Vec3d[18];
        for (int i = 0; i < p.length; i++) {
            p[i] = from.lerp(to, i / 17.0);
            if (i > 0 && i < 17) {
                p[i] = p[i].add((r.nextDouble() - 0.5) * spread, (r.nextDouble() - 0.5) * spread, (r.nextDouble() - 0.5) * spread);
            }
        }
        WorldFx.ribbon(p, (float) Math.min(0.05, 0.02 + spread * 0.012), rgb, a);
    }

    private static void bolt(Vec3d at, double t) {
        float a = (float) (1 - t / 0.4);
        long roll = (long) (t * 22);
        jagged(at.add(1.2, 28, -0.8), at, 2.2, 0x8FB6FF, a, roll);
        Random r = new Random(roll + 9);
        for (int i = 0; i < 5; i++) {
            Vec3d from = at.add(0.6 * r.nextDouble(), 4 + r.nextDouble() * 14, -0.4 * r.nextDouble());
            jagged(from, from.add(r.nextDouble() * 5 - 2.5, -r.nextDouble() * 4, r.nextDouble() * 5 - 2.5), 0.8, 0x8FB6FF, a * 0.6f, roll + i);
        }
        WorldFx.sprite("glow", at.add(0, 0.6, 0), 3.5f, WorldFx.alpha(a * 0.8f, 0xCFE0FF));
    }

    private static void crystal(Vec3d c, double r, double turn, float a) {
        Vec3d top = c.add(0, r * 1.5, 0), bottom = c.add(0, -r * 1.5, 0);
        for (int i = 0; i < 6; i++) {
            Vec3d p = WorldFx.around(c, turn + i * Math.PI / 3, r), q = WorldFx.around(c, turn + (i + 1) * Math.PI / 3, r);
            int light = WorldFx.alpha(a, i % 2 == 0 ? 0x3A2460 : 0x1B1030), dark = WorldFx.alpha(a, 0x0B0614);
            int edge = WorldFx.alpha(a, 0x8E5CFF);
            WorldFx.quad(top, edge, p, light, q, light, top, edge);
            WorldFx.quad(bottom, dark, q, light, p, light, bottom, dark);
            WorldFx.line(top, p, 0.012f, edge);
            WorldFx.line(bottom, p, 0.012f, edge);
            WorldFx.line(p, q, 0.012f, edge);
        }
        WorldFx.sprite("glow", c, (float) (r * 3), WorldFx.alpha(a * 0.5f, 0x7A48E0));
    }

    /** A coffin drops from the sky onto the target. */
    private static void coffin(WorldRenderContext ctx, Ghost g, double t, double h, Vec3d mid, Vec3d forward, Vec3d side) {
        double fall = Math.min(1, t / 0.75);
        double y = 11 * (1 - fall * fall);
        double top = y + 0.55;
        double squash = Math.min(1, Math.max(0.05, top < h ? top / h : 1));
        if (t < 0.75) {
            List<Piece> model = g.model;
            if (squash < 1) {
                model = new ArrayList<>(g.model.size());
                for (Piece p : g.model) {
                    Point[] q = new Point[4];
                    for (int i = 0; i < 4; i++) {
                        Point o = p.q[i];
                        q[i] = new Point(new Vec3d(o.p.x, o.p.y * squash, o.p.z), o.color, o.u, o.v, o.overlay, o.light, o.nx, o.ny, o.nz);
                    }
                    model.add(new Piece(p.layer, q));
                }
            }
            part(ctx, g, model, Vec3d.ZERO, mid, forward, 0, 0, 1, null);
        }
        float a = (float) (1 - ease((t - 3.0) / 0.9));
        Vec3d c = g.origin.add(0, y, 0);
        double wide = Math.max(1, g.entity.getWidth() * 1.5);
        // Outline of the classic six-sided lid: {along, half width}
        double[][] shape = {{-1.05, 0.28}, {0.45, 0.52}, {1.05, 0.34}};
        for (int i = 0; i < 2; i++) {
            Vec3d a0 = c.add(forward.multiply(shape[i][0] * wide)), a1 = c.add(forward.multiply(shape[i + 1][0] * wide));
            Vec3d w0 = side.multiply(shape[i][1] * wide), w1 = side.multiply(shape[i + 1][1] * wide);
            Vec3d lift = new Vec3d(0, 0.55, 0);
            slab(a0.add(w0), a1.add(w1), a1.add(w1).add(lift), a0.add(w0).add(lift), 0.85, a);
            slab(a0.subtract(w0), a1.subtract(w1), a1.subtract(w1).add(lift), a0.subtract(w0).add(lift), 0.62, a);
            slab(a0.add(w0).add(lift), a1.add(w1).add(lift), a1.subtract(w1).add(lift), a0.subtract(w0).add(lift), 1.0, a);
            for (int s = -1; s <= 1; s += 2) {
                tube(a0.add(w0.multiply(s)).add(lift), a1.add(w1.multiply(s)).add(lift), 0.035, 0.035, 0xC89A45, a);
                tube(a0.add(w0.multiply(s)), a1.add(w1.multiply(s)), 0.035, 0.035, 0xC89A45, a);
            }
        }
        for (int end = 0; end <= 2; end += 2) {
            Vec3d at = c.add(forward.multiply(shape[end][0] * wide)), w = side.multiply(shape[end][1] * wide);
            slab(at.add(w), at.subtract(w), at.subtract(w).add(0, 0.55, 0), at.add(w).add(0, 0.55, 0), 0.75, a);
        }
        Vec3d lid = c.add(0, 0.58, 0);
        tube(lid.add(forward.multiply(-0.35 * wide)), lid.add(forward.multiply(0.65 * wide)), 0.045, 0.045, 0xE8C15A, a);
        tube(lid.add(forward.multiply(0.3 * wide)).add(side.multiply(-0.25 * wide)),
                lid.add(forward.multiply(0.3 * wide)).add(side.multiply(0.25 * wide)), 0.045, 0.045, 0xE8C15A, a);
        double puff = (t - 0.75) / 0.9;
        if (puff > 0 && puff < 1) {
            for (int i = 0; i < 46; i++) {
                double turn = i * 2.4, r = 0.4 + ease(puff) * (0.8 + seed(i) * 1.8);
                puff(g.origin.add(Math.cos(turn) * r, 0.15 + seed(i + 2) * puff * 0.9, Math.sin(turn) * r), 0.25 + puff * 0.45,
                        (float) (1 - puff) * 0.45f, 0xA3947C);
            }
            for (int i = 0; i < 220; i++) {
                double turn = seed(i) * Math.PI * 2, r = 0.5 + puff * (1 + seed(i + 1) * 2.5);
                speck(g.origin.add(Math.cos(turn) * r, Math.max(0.03, puff * (seed(i + 2) * 3) - puff * puff * 2.4), Math.sin(turn) * r),
                        0.012 + seed(i + 3) * 0.022, WorldFx.alpha((float) (1 - puff), 0x6E5A40));
            }
        }
    }

    /** The victim becomes a see-through neon blue ghost and floats away. */
    private static void spirit(Ghost g, double t, double h) {
        double rise = 0.25 * t + 0.28 * t * t;
        float a = (float) (Math.min(1, t * 3) * (1 - ease((t - 3.6) / 1.8)));
        if (a <= 0.01f) return;
        Vec3d base = g.origin.add(0, rise, 0);
        int body = WorldFx.alpha(a * 0.28f, 0x38B8FF), edge = WorldFx.alpha(a * 0.5f, 0x9BE8FF);
        for (int i = 0; i < g.model.size(); i++) {
            Point[] q = g.model.get(i).q;
            Vec3d[] at = new Vec3d[4];
            for (int j = 0; j < 4; j++) {
                Vec3d p = q[j].p;
                // The lower part sways like mist
                double sway = Math.sin(t * 4 + p.y * 5) * 0.05 * Math.max(0, 1 - p.y / h);
                at[j] = base.add(p.x + sway, p.y, p.z + sway);
            }
            WorldFx.glow(at[0], body, at[1], body, at[2], body, at[3], body);
            if (i % 4 == 0) WorldFx.line(at[0], at[1], 0.008f, edge);
        }
        WorldFx.sprite("glow", base.add(0, h * 0.55, 0), 1.1f, WorldFx.alpha(a * 0.35f, 0x40C0FF));
        for (int i = 0; i < 14; i++) {
            double life = (t * 0.8 + seed(i)) % 1, turn = seed(i + 1) * Math.PI * 2 + t * 2;
            speck(base.add(Math.cos(turn) * 0.4, h * 0.5 - life * 1.2, Math.sin(turn) * 0.4), 0.014,
                    WorldFx.alpha(a * (float) (1 - life), 0xBFF0FF));
        }
    }

    /** A wooden board cut from the plank part of the texture. */
    private static void slab(Vec3d a, Vec3d b, Vec3d c, Vec3d d, double shade, float alpha) {
        float wide = (float) Math.min(1, a.distanceTo(b) / 2.4), tall = (float) Math.min(0.5, a.distanceTo(d) / 4);
        int k = (int) (255 * shade);
        WorldFx.textured("swordsmen", new Vec3d[]{a, b, c, d}, new float[]{0, wide, wide, 0},
                new float[]{0.5f, 0.5f, 0.5f + tall, 0.5f + tall}, (int) (255 * alpha) << 24 | k << 16 | k << 8 | k);
    }

    /** The target turns to glass, tries to fly, falls and shatters into 7 to 12 pieces. */
    private static void glass(WorldRenderContext ctx, Ghost g, double t, double h, Vec3d mid, Vec3d side) {
        double rise = 1.8 * ease((t - 0.4) / 1.2);
        double wobble = ease((t - 1.5) / 0.3) * (1 - ease((t - 2.3) / 0.1));
        double fall = Math.max(0, Math.min(1, (t - 2.25) / 0.45));
        double y = rise * (1 - fall * fall) + Math.sin(t * 22) * 0.08 * wobble;
        int count = 7 + (int) (g.born % 6);
        Vec3d[] seeds = new Vec3d[count];
        for (int i = 0; i < count; i++) {
            double a = i * 2.4 + seed(i + (int) (g.born % 97));
            seeds[i] = new Vec3d(Math.cos(a) * 0.3, h * (i + 0.5) / count, Math.sin(a) * 0.3);
        }
        double broken = Math.max(0, t - 2.7);
        float a = (float) (Math.min(1, t * 3) * (1 - ease((t - 3.9) / 0.6)));
        double angle = Math.sin(t * 9) * 0.3 * wobble;
        for (int index = 0; index < g.model.size(); index++) {
            Piece piece = g.model.get(index);
            int near = 0;
            for (int i = 1; i < count; i++) {
                if (piece.middle().squaredDistanceTo(seeds[i]) < piece.middle().squaredDistanceTo(seeds[near])) near = i;
            }
            Vec3d[] at = new Vec3d[4];
            for (int j = 0; j < 4; j++) {
                Vec3d p = piece.q[j].p;
                if (broken > 0) {
                    // Each piece flies out, turns and comes to rest on the ground
                    Vec3d centre = seeds[near], away = new Vec3d(centre.x, 0, centre.z).normalize();
                    double k = Math.min(1, broken / 0.6);
                    Vec3d axis = new Vec3d(-away.z, 0.2, away.x).normalize();
                    p = spin(p.subtract(centre), axis, k * (1.2 + seed(near) * 2)).add(centre)
                            .add(away.multiply(ease(k) * (0.5 + seed(near + 4))));
                    p = new Vec3d(p.x, Math.max(0.03 + seed(near + 8) * 0.05, p.y - centre.y * k * k), p.z);
                    at[j] = g.origin.add(p);
                } else {
                    at[j] = g.origin.add(0, y, 0).add(mid).add(spin(p.subtract(mid), side, angle));
                }
            }
            Vec3d n = at[1].subtract(at[0]).crossProduct(at[3].subtract(at[0])).normalize();
            Vec3d view = ctx.camera().getPos().subtract(at[0]).normalize();
            double rim = 1 - Math.abs(n.dotProduct(view));
            double shine = Math.pow(Math.abs(n.dotProduct(new Vec3d(0.4, 0.8, 0.45).normalize())), 12);
            int rgb = shine > 0.5 ? 0xFFFFFF : 0xA9E4FF;
            int color = WorldFx.alpha(a * (float) Math.min(0.9, 0.22 + rim * 0.35 + shine * 0.5), rgb);
            WorldFx.quad(at[0], color, at[1], color, at[2], color, at[3], color);
            // Bright crack lines along some of the edges
            if (index % 9 == 0) WorldFx.line(at[0], at[1], 0.006f, WorldFx.alpha(a * 0.8f, 0xFFFFFF));
        }
        if (t > 2.7 && t < 3.0) WorldFx.sprite("glow", g.origin.add(0, 0.3, 0), 1.6f, WorldFx.alpha((float) (3.0 - t) * 2, 0xCFF1FF));
    }
}
