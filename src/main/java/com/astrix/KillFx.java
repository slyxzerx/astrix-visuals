package com.astrix;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.WeakHashMap;

/** A killed mob or player grows wings, looks around and flies up into the sky. */
public final class KillFx {
    private static final double LENGTH = 5.2;

    private record Ghost(LivingEntity entity, Vec3d origin, float yaw, long born, int kind) {}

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
            if (kind == 3) kind = chance.nextInt(3);
            dead.add(e);
            ghosts.add(new Ghost(l, e.getPos(), l.bodyYaw, now, kind));
        }
    }

    private static double ease(double v) {
        v = Math.max(0, Math.min(1, v));
        return v * v * (3 - 2 * v);
    }

    /** Head turn in degrees: left, then right, then straight again. */
    private static float look(double t) {
        return (float) (-60 * ease((t - 1.7) / 0.4) + 120 * ease((t - 2.4) / 0.5) - 60 * ease((t - 3.2) / 0.3));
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
        LivingEntity e = g.entity;
        double climb = Math.max(0, t - 3.5);
        double y = 1.3 * ease((t - 0.6) / 1.2) + Math.sin(t * 5) * 0.06 * ease(t - 1) + 6 * climb * climb;
        float alpha = (float) (1 - ease((t - 4.4) / 0.8));
        float shrink = 0.35f + 0.65f * alpha;
        Vec3d pos = g.origin.add(0, y, 0);
        float headYaw = g.yaw + look(t);

        model(mc, ctx, e, pos, g.yaw, headYaw, shrink);

        boolean angel = g.kind == 0;
        float height = e.getHeight() * shrink, width = e.getWidth() * shrink;
        boolean upright = e instanceof PlayerEntity || e.getHeight() > e.getWidth() * 2.4f;
        double body = Math.toRadians(g.yaw), turn = Math.toRadians(headYaw);
        Vec3d forward = new Vec3d(-Math.sin(body), 0, Math.cos(body));
        Vec3d side = new Vec3d(-Math.cos(body), 0, -Math.sin(body));

        Vec3d back = pos.add(forward.multiply(upright ? -0.19 * shrink : 0)).add(0, height * (upright ? 0.68 : 0.82), 0);
        double span = Math.max(1.0, Math.max(height, width) * (0.55 + Features.value("killEffect", 0) * 0.8));
        double open = ease(t / 1.0);
        double flap = climb > 0 ? Math.sin(t * 12) * 0.42 : Math.sin(t * 5.5) * 0.24;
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
            Vec3d p = pos.add(Math.cos(a) * (0.4 + i % 5 * 0.14), height * 0.9 - life * (1.2 + climb * 3), Math.sin(a) * (0.4 + i % 4 * 0.16));
            WorldFx.sprite("glow", p, 0.06f, WorldFx.alpha(alpha * (float) (1 - life) * (float) open,
                    angel ? 0xFFE9A8 : 0xFF3A22));
        }
    }

    /** The real model of the victim, standing straight, with its head turning. */
    private static void model(MinecraftClient mc, WorldRenderContext ctx, LivingEntity e, Vec3d pos, float bodyYaw, float headYaw,
                              float scale) {
        float oldHead = e.headYaw, oldPrevHead = e.prevHeadYaw, oldBody = e.bodyYaw, oldPrevBody = e.prevBodyYaw;
        float oldYaw = e.getYaw(), oldPrevYaw = e.prevYaw, oldPitch = e.getPitch(), oldPrevPitch = e.prevPitch;
        int oldDeath = e.deathTime, oldHurt = e.hurtTime;
        EntityPose oldPose = e.getPose();
        e.headYaw = e.prevHeadYaw = headYaw;
        e.bodyYaw = e.prevBodyYaw = e.prevYaw = bodyYaw;
        e.setYaw(bodyYaw);
        e.setPitch(-8);
        e.prevPitch = -8;
        e.deathTime = 0;
        e.hurtTime = 0;
        e.setPose(EntityPose.STANDING);

        Vec3d camera = ctx.camera().getPos();
        var matrices = ctx.matrixStack();
        matrices.push();
        matrices.translate(pos.x - camera.x, pos.y - camera.y, pos.z - camera.z);
        matrices.scale(scale, scale, scale);
        mc.getEntityRenderDispatcher().render(e, 0, 0, 0, ctx.tickCounter().getTickDelta(false), matrices, ctx.consumers(), 0xF000F0);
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
}
