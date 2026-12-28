package com.astrix;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

/** Decoration around the visible mob or player you are aiming at. Hidden behind walls and for invisible ones. */
public final class TargetEsp {
    public static final String[] NAMES = {"Кольцо", "Призраки", "Кристаллы", "Квадрат"};
    private static Entity last;
    private static long lastTime;

    public static void register() {
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (world.isClient) {
                last = entity;
                lastTime = System.currentTimeMillis();
            }
            return ActionResult.PASS;
        });
        WorldRenderEvents.AFTER_ENTITIES.register(TargetEsp::render);
    }

    private static void render(WorldRenderContext context) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!Config.flag("targetEsp") || context.consumers() == null || context.matrixStack() == null || mc.player == null) return;
        Entity target = mc.targetedEntity;
        if (target == null && System.currentTimeMillis() - lastTime < 3000) target = last;
        if (!(target instanceof LivingEntity) || !target.isAlive() || target.isInvisible()
                || target.getWorld() != mc.world || !mc.player.canSee(target)) return;

        Vec3d at = target.getLerpedPos(context.tickCounter().getTickDelta(false)).subtract(context.camera().getPos());
        Matrix4f m = context.matrixStack().peek().getPositionMatrix();
        VertexConsumer v = context.consumers().getBuffer(RenderLayer.getDebugQuads());
        float x = (float) at.x;
        float y = (float) at.y;
        float z = (float) at.z;
        float h = target.getHeight();
        float r = target.getWidth() * 0.95f;
        int rgb = Config.accent() & 0xFFFFFF;
        double time = System.currentTimeMillis() / 1000.0;
        int style = (int) Config.num("espStyle", 0);

        if (style == 0) {
            float wave = (float) Math.sin(time * 2.4);
            float ringY = y + h * (0.5f + 0.5f * wave);
            float trail = -(float) Math.cos(time * 2.4) * h * 0.22f;
            for (int i = 0; i < 64; i++) {
                double a = Math.PI * 2 * i / 64;
                double b = Math.PI * 2 * (i + 1) / 64;
                float x0 = x + (float) Math.cos(a) * r, z0 = z + (float) Math.sin(a) * r;
                float x1 = x + (float) Math.cos(b) * r, z1 = z + (float) Math.sin(b) * r;
                vertex(v, m, x0, ringY, z0, 0xD0000000 | rgb);
                vertex(v, m, x1, ringY, z1, 0xD0000000 | rgb);
                vertex(v, m, x1, ringY + trail, z1, rgb);
                vertex(v, m, x0, ringY + trail, z0, rgb);
                vertex(v, m, x0, ringY - 0.012f, z0, 0xFFFFFFFF);
                vertex(v, m, x1, ringY - 0.012f, z1, 0xFFFFFFFF);
                vertex(v, m, x1, ringY + 0.012f, z1, 0xFFFFFFFF);
                vertex(v, m, x0, ringY + 0.012f, z0, 0xFFFFFFFF);
            }
        } else if (style == 1) {
            for (int ghost = 0; ghost < 3; ghost++) {
                for (int tail = 0; tail < 18; tail++) {
                    double a = time * 3 - tail * 0.13 + ghost * Math.PI * 2 / 3;
                    float py = y + h * 0.5f + (float) Math.sin(a * 0.7 + ghost) * h * 0.35f;
                    float size = 0.075f * (1 - tail / 20f);
                    octahedron(v, m, x + (float) Math.cos(a) * r, py, z + (float) Math.sin(a) * r, size, size,
                            ((int) (220 * (1 - tail / 18f)) << 24) | rgb);
                }
            }
        } else if (style == 2) {
            for (int i = 0; i < 8; i++) {
                double a = time * 1.2 + i * Math.PI / 4;
                float py = y + h * (0.2f + 0.6f * (i % 3) / 2f) + (float) Math.sin(time * 2 + i) * 0.08f;
                float px = x + (float) Math.cos(a) * r * 1.1f;
                float pz = z + (float) Math.sin(a) * r * 1.1f;
                octahedron(v, m, px, py, pz, 0.07f, 0.17f, 0xC0000000 | rgb);
                octahedron(v, m, px, py, pz, 0.11f, 0.25f, 0x35000000 | rgb);
            }
        } else {
            float py = y + h * 0.5f + (float) Math.sin(time * 2) * h * 0.4f;
            double spin = time * 1.5;
            for (int i = 0; i < 4; i++) {
                double a = spin + i * Math.PI / 2;
                double b = a + Math.PI / 2;
                float outer = r * 1.35f;
                float inner = outer - 0.05f;
                vertex(v, m, x + (float) Math.cos(a) * outer, py, z + (float) Math.sin(a) * outer, 0xF0000000 | rgb);
                vertex(v, m, x + (float) Math.cos(b) * outer, py, z + (float) Math.sin(b) * outer, 0xF0000000 | rgb);
                vertex(v, m, x + (float) Math.cos(b) * inner, py, z + (float) Math.sin(b) * inner, 0xF0000000 | rgb);
                vertex(v, m, x + (float) Math.cos(a) * inner, py, z + (float) Math.sin(a) * inner, 0xF0000000 | rgb);
            }
        }
    }

    private static void octahedron(VertexConsumer v, Matrix4f m, float x, float y, float z, float r, float h, int color) {
        float[][] side = {{r, 0}, {0, r}, {-r, 0}, {0, -r}};
        for (int i = 0; i < 4; i++) {
            float[] a = side[i];
            float[] b = side[(i + 1) % 4];
            for (float tip : new float[]{h, -h}) {
                int shade = tip > 0 ? color : (color & 0xFF000000) | ((color & 0xFEFEFE) >> 1);
                vertex(v, m, x, y + tip, z, shade);
                vertex(v, m, x + a[0], y, z + a[1], color);
                vertex(v, m, x + b[0], y, z + b[1], color);
                vertex(v, m, x, y + tip, z, shade);
            }
        }
    }

    private static void vertex(VertexConsumer v, Matrix4f m, float x, float y, float z, int color) {
        v.vertex(m, x, y, z).color(color);
    }
}
