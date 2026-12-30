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
    private static final double LENGTH = 4.6;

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
            if (kind == 3) {
                kind = chance.nextInt(9);
                if (kind == 3) kind = 9;
            }
            dead.add(e);
            ghosts.add(new Ghost(l, e.getPos(), l.bodyYaw, now, kind));
        }
    }

    private static double ease(double v) {
        v = Math.max(0, Math.min(1, v));
        return v * v * (3 - 2 * v);
    }

    static void render(WorldRenderContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (ghosts.isEmpty() || mc.world == null || ctx.matrixStack() == null || ctx.consumers() == null) return;
        WorldFx.begin(ctx);
        long now = System.currentTimeMillis();
        double slow = 0.6 + Features.value("killEffect", 1) * 0.8;
        ghosts.removeIf(g -> (now - g.born) / 1000.0 / slow > LENGTH || g.entity.getWorld() != mc.world);
        Config.use("killEffect");
        for (Ghost g : ghosts) draw(mc, ctx, g, (now - g.born) / 1000.0 / slow);
        Config.use(null);
    }

    private static void draw(MinecraftClient mc, WorldRenderContext ctx, Ghost g, double t) {
        if (g.kind > 3) {
            special(mc, ctx, g, t);
            return;
        }
        LivingEntity e = g.entity;
        // Wings open first, then a fast take-off that slows down high up
        double flight = Math.max(0, Math.min(1, (t - 0.9) / 3.4));
        double climb = flight;
        double y = 17 * (1 - Math.pow(1 - flight, 3));
        float alpha = (float) (1 - ease((t - 3.6) / 0.9));
        float shrink = 0.35f + 0.65f * alpha;
        Vec3d pos = g.origin.add(0, y, 0);
        float headYaw = g.yaw;

        model(mc, ctx.consumers(), ctx.matrixStack(), ctx.camera().getPos(), e, pos, g.yaw, headYaw, shrink, ctx.tickCounter().getTickDelta(false));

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
                for (int x = 0; x < 3; x++) {
                    for (int y = 0; y < 3; y++) {
                        double x0 = x / 3.0, x1 = (x + 1) / 3.0, y0 = y / 3.0, y1 = (y + 1) / 3.0;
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
                double age = (dust - limit) * 2.5;
                if (age < 1) {
                    Vec3d p = g.origin.add(shift).add(mid).add(spin(piece.middle().subtract(mid), axis, angle))
                            .add((seed(i + 7) - 0.5) * age * 0.5, age * 0.6, (seed(i + 13) - 0.5) * age * 0.5);
                    WorldFx.sprite("glow", p, (float) (0.05 * (1 - age * 0.6)), WorldFx.alpha((float) (1 - age), 0xC9B9A0));
                }
                continue;
            }
            for (int k = 1; k + 1 < shape.size(); k += 2) {
                Point[] q = {shape.get(0), shape.get(k), shape.get(k + 1), shape.get(Math.min(k + 2, shape.size() - 1))};
                Vec3d[] at = new Vec3d[4];
                for (int j = 0; j < 4; j++) at[j] = g.origin.add(shift).add(mid).add(spin(q[j].p.subtract(mid), axis, angle));
                emit(ctx.consumers(), m, camera, piece.layer, q, at, shade);
            }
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
            case 4, 5 -> slash(ctx, g, t, h, mid, forward, side, g.kind == 5);
            case 6 -> seal(ctx, g, t, h, mid, side);
            case 7 -> {
                if (t < 0.4) bolt(g.origin, t);
                double dust = ease((t - 0.9) / 2.2);
                part(ctx, g, g.model, Vec3d.ZERO, mid, up, 0, dust, t < 0.12 ? 1 : 0.22, null);
            }
            case 8 -> coffin(ctx, g, t, h, mid, forward, side);
            default -> glass(ctx, g, t, h, mid, side);
        }
    }

    /** An own-design swordsman dashes through the target, which falls apart in two halves. */
    private static void slash(WorldRenderContext ctx, Ghost g, double t, double h, Vec3d mid, Vec3d forward, Vec3d side,
                              boolean water) {
        double dash = ease((t - 0.8) / 0.18);
        Vec3d start = g.origin.add(side.multiply(-2.6)), end = g.origin.add(side.multiply(2.6));
        float fade = (float) (Math.min(1, t * 4) * (1 - ease((t - 2.2) / 0.6)));
        if (fade > 0) swordsman(start.lerp(end, dash), side, forward, dash > 0 && dash < 1 ? 1 : t < 0.8 ? 0 : 2, water, fade);
        int glow = water ? 0x3FB8FF : 0xBFE4FF;
        if (t > 0.8 && t < 1.7) {
            float a = (float) (1 - (t - 0.8) / 0.9);
            Vec3d from = start.add(0, h * 0.55, 0), to = start.lerp(end, dash).add(0, h * 0.55, 0);
            if (water) {
                for (int wave = 0; wave < 3; wave++) {
                    Vec3d previous = from;
                    for (int i = 1; i <= 40; i++) {
                        double k = i / 40.0;
                        Vec3d next = from.lerp(to, k).add(forward.multiply(Math.cos(k * 14 + wave * 2.1 + t * 9) * 0.45))
                                .add(0, Math.sin(k * 14 + wave * 2.1 + t * 9) * 0.45, 0);
                        WorldFx.beam(previous, next, 0.05f, wave == 0 ? 0xDDF6FF : glow, a);
                        previous = next;
                    }
                }
            } else {
                jagged(from, to, 0.22, glow, a, (long) (t * 30));
                jagged(from, to, 0.45, 0x8AB4FF, a * 0.6f, (long) (t * 30) + 5);
            }
        }
        // The target stays whole for a moment after the cut
        Vec3d normal = new Vec3d(0, 1, 0).add(side.multiply(0.35)).normalize();
        if (t < 1.25) {
            part(ctx, g, g.model, Vec3d.ZERO, mid, forward, 0, 0, 1, null);
            return;
        }
        double fall = t - 1.25;
        if (fall < 0.2) WorldFx.beam(g.origin.add(mid).add(side.multiply(-0.9)).add(0, 0.32, 0),
                g.origin.add(mid).add(side.multiply(0.9)).add(0, -0.32, 0), 0.03f, 0xFFFFFF, (float) (1 - fall * 5));
        double dust = ease((t - 2.4) / 1.8);
        double drop = Math.min(1, fall / 0.8);
        Vec3d top = side.multiply(-0.7 * ease(drop)).add(0, -h * 0.45 * drop * drop, 0);
        part(ctx, g, g.model, top, mid, forward, 1.3 * drop * drop, dust, 1, normal);
        Vec3d bottom = side.multiply(0.25 * ease(drop)).add(0, -h * 0.12 * drop, 0);
        part(ctx, g, g.model, bottom, mid, forward, -0.7 * drop * drop, dust, 1, normal.multiply(-1));
    }

    /** Smooth round-limbed swordsman; pose 0 is the drawing stance, 1 the dash, 2 the finish. */
    private static void swordsman(Vec3d feet, Vec3d ahead, Vec3d across, int pose, boolean water, float a) {
        int cloth = water ? 0x123A66 : 0x2B2F45, trim = water ? 0x7FE0E8 : 0xC9D6F2, skin = 0xE2B48C;
        double low = pose == 0 ? 0.62 : pose == 1 ? 0.7 : 0.9;
        Vec3d hip = feet.add(0, low, 0), chest = hip.add(ahead.multiply(pose == 2 ? 0.05 : 0.28)).add(0, 0.55, 0);
        Vec3d head = chest.add(ahead.multiply(0.08)).add(0, 0.34, 0);
        for (int s = -1; s <= 1; s += 2) {
            Vec3d knee = feet.add(ahead.multiply(s * 0.34)).add(across.multiply(s * 0.14)).add(0, low * 0.5, 0);
            Vec3d foot = feet.add(ahead.multiply(s * 0.55 - 0.1)).add(across.multiply(s * 0.16));
            tube(hip, knee, 0.13, 0.11, cloth, a);
            tube(knee, foot, 0.11, 0.07, trim, a);
        }
        tube(hip, chest, 0.17, 0.23, cloth, a);
        tube(chest.add(0, -0.04, 0), chest.add(0, 0.08, 0), 0.24, 0.13, trim, a);
        tube(head.add(0, -0.15, 0), head.add(0, 0, 0), 0.1, 0.16, skin, a);
        tube(head, head.add(0, 0.13, 0), 0.17, 0.11, water ? cloth : 0xDDE4F5, a);
        tube(head.add(0, 0.13, 0), head.add(0, 0.17, 0), 0.11, 0.01, water ? cloth : 0xDDE4F5, a);
        Vec3d hand = pose == 0 ? hip.add(ahead.multiply(0.2)).add(0, 0.12, 0) : chest.add(ahead.multiply(0.65)).add(0, -0.15, 0);
        for (int s = -1; s <= 1; s += 2) {
            Vec3d shoulder = chest.add(across.multiply(s * 0.25));
            Vec3d elbow = shoulder.lerp(hand, 0.5).add(across.multiply(s * 0.14)).add(0, -0.1, 0);
            tube(shoulder, elbow, 0.09, 0.075, cloth, a);
            tube(elbow, hand, 0.075, 0.045, skin, a);
        }
        Vec3d point = pose == 0 ? hand.add(ahead.multiply(-0.95)).add(0, -0.25, 0) : hand.add(ahead.multiply(0.9)).add(0, pose == 1 ? 0.1 : -0.5, 0);
        tube(hand, point, 0.028, 0.004, pose == 0 ? 0x181B28 : 0xF4F8FF, a);
        // Long scarf streaming behind
        Vec3d previous = chest.add(0, 0.12, 0);
        for (int i = 1; i <= 10; i++) {
            Vec3d next = chest.add(ahead.multiply(-i * 0.11)).add(0, 0.12 + Math.sin(System.currentTimeMillis() / 90.0 - i * 0.7) * 0.05 * i / 3, 0);
            tube(previous, next, 0.055, 0.045, water ? 0xE8FBFF : 0x6E86D6, a);
            previous = next;
        }
    }

    private static void jagged(Vec3d from, Vec3d to, double spread, int rgb, float a, long roll) {
        Random r = new Random(roll);
        Vec3d previous = from;
        for (int i = 1; i <= 14; i++) {
            Vec3d next = from.lerp(to, i / 14.0);
            if (i < 14) next = next.add((r.nextDouble() - 0.5) * spread, (r.nextDouble() - 0.5) * spread, (r.nextDouble() - 0.5) * spread);
            WorldFx.beam(previous, next, 0.035f, rgb, a);
            WorldFx.beam(previous, next, 0.01f, 0xFFFFFF, a);
            previous = next;
        }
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

    /** A dark crystal catches the target with chains, pulls it in, drops and crumbles. */
    private static void seal(WorldRenderContext ctx, Ghost g, double t, double h, Vec3d mid, Vec3d side) {
        double drop = ease((t - 2.3) / 0.45);
        Vec3d home = g.origin.add(side.multiply(1.6)).add(0, h + 0.9, 0);
        Vec3d at = home.lerp(g.origin.add(side.multiply(1.6)).add(0, 0.42, 0), drop);
        double grow = ease(t / 0.5), crumble = ease((t - 3.0) / 1.3);
        double pull = ease((t - 1.2) / 0.9);
        if (t < 2.15) {
            double reach = ease((t - 0.45) / 0.5);
            Vec3d target = g.origin.add(mid).lerp(at, pull);
            for (int c = 0; c < 4 && reach > 0; c++) {
                Vec3d previous = at;
                for (int i = 1; i <= 18; i++) {
                    double k = i / 18.0 * reach;
                    double wrap = c * Math.PI / 2 + k * 9 + t * 4;
                    Vec3d next = at.lerp(target, k).add(Math.cos(wrap) * 0.45 * k * (1 - pull), Math.sin(k * 3.1) * (c - 1.5) * 0.25,
                            Math.sin(wrap) * 0.45 * k * (1 - pull));
                    tube(previous, next, i % 2 == 0 ? 0.045 : 0.025, i % 2 == 0 ? 0.025 : 0.045, 0x5B4A78, 1f);
                    previous = next;
                }
            }
            // The target shrinks on its way into the crystal
            double size = 1 - pull * 0.97;
            List<Piece> small = new ArrayList<>(g.model.size());
            for (Piece p : g.model) {
                Point[] q = new Point[4];
                for (int i = 0; i < 4; i++) {
                    Point o = p.q[i];
                    q[i] = new Point(mid.add(o.p.subtract(mid).multiply(size)), o.color, o.u, o.v, o.overlay, o.light, o.nx, o.ny, o.nz);
                }
                small.add(new Piece(p.layer, q));
            }
            part(ctx, g, small, target.subtract(g.origin).subtract(mid), mid, new Vec3d(0, 1, 0), pull * 12, 0, 1 - pull * 0.6, null);
        }
        crystal(at, 0.42 * grow * (1 - crumble), t * 1.6 * (1 - drop), (float) (1 - crumble));
        for (int i = 0; i < 70 && crumble > 0; i++) {
            double a = seed(i) * Math.PI * 2, r = seed(i + 3) * 0.7 * crumble;
            WorldFx.sprite("glow", at.add(Math.cos(a) * r, seed(i + 5) * crumble * 0.9 - 0.3, Math.sin(a) * r), 0.05f,
                    WorldFx.alpha((float) (1 - crumble), 0x9A86C8));
        }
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
            slab(a0.add(w0), a1.add(w1), a1.add(w1).add(lift), a0.add(w0).add(lift), 0x4A2A14, a);
            slab(a0.subtract(w0), a1.subtract(w1), a1.subtract(w1).add(lift), a0.subtract(w0).add(lift), 0x3C2210, a);
            slab(a0.add(w0).add(lift), a1.add(w1).add(lift), a1.subtract(w1).add(lift), a0.subtract(w0).add(lift), 0x6B3E1E, a);
            for (int s = -1; s <= 1; s += 2) {
                tube(a0.add(w0.multiply(s)).add(lift), a1.add(w1.multiply(s)).add(lift), 0.035, 0.035, 0xC89A45, a);
                tube(a0.add(w0.multiply(s)), a1.add(w1.multiply(s)), 0.035, 0.035, 0xC89A45, a);
            }
        }
        for (int end = 0; end <= 2; end += 2) {
            Vec3d at = c.add(forward.multiply(shape[end][0] * wide)), w = side.multiply(shape[end][1] * wide);
            slab(at.add(w), at.subtract(w), at.subtract(w).add(0, 0.55, 0), at.add(w).add(0, 0.55, 0), 0x52301A, a);
        }
        Vec3d lid = c.add(0, 0.58, 0);
        tube(lid.add(forward.multiply(-0.35 * wide)), lid.add(forward.multiply(0.65 * wide)), 0.045, 0.045, 0xE8C15A, a);
        tube(lid.add(forward.multiply(0.3 * wide)).add(side.multiply(-0.25 * wide)),
                lid.add(forward.multiply(0.3 * wide)).add(side.multiply(0.25 * wide)), 0.045, 0.045, 0xE8C15A, a);
        double puff = (t - 0.75) / 0.9;
        if (puff > 0 && puff < 1) {
            for (int i = 0; i < 60; i++) {
                double turn = i * Math.PI * 2 / 60, r = 0.5 + ease(puff) * (1.2 + seed(i));
                WorldFx.sprite("glow", g.origin.add(Math.cos(turn) * r, 0.1 + seed(i + 2) * puff * 0.6, Math.sin(turn) * r), 0.16f,
                        WorldFx.alpha((float) (1 - puff) * 0.7f, 0xB5A58C));
            }
        }
    }

    private static void slab(Vec3d a, Vec3d b, Vec3d c, Vec3d d, int rgb, float alpha) {
        int color = WorldFx.alpha(alpha, rgb), shade = WorldFx.alpha(alpha, scaled(rgb, 0.7));
        WorldFx.quad(a, shade, b, shade, c, color, d, color);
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
