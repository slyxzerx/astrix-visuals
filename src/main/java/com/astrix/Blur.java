package com.astrix;

import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.client.MinecraftClient;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL30;

import java.nio.ByteBuffer;

/** Blur made by shrinking the screen and stretching it back with linear filtering. */
public final class Blur {
    private static final int LEVELS = 6;
    private static final int[] fbo = new int[LEVELS];
    private static final int[] tex = new int[LEVELS];
    private static final int[] w = new int[LEVELS];
    private static final int[] h = new int[LEVELS];

    private static void resize(int width, int height) {
        if (w[0] == width && h[0] == height) return;
        for (int i = 0; i < LEVELS; i++) {
            if (fbo[i] != 0) {
                GL30.glDeleteFramebuffers(fbo[i]);
                GlStateManager._deleteTexture(tex[i]);
            }
            w[i] = Math.max(1, width >> i);
            h[i] = Math.max(1, height >> i);
            tex[i] = GlStateManager._genTexture();
            GlStateManager._bindTexture(tex[i]);
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, w[i], h[i], 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
            fbo[i] = GL30.glGenFramebuffers();
            GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, fbo[i]);
            GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, tex[i], 0);
        }
        GlStateManager._bindTexture(0);
    }

    private static void copy(int from, int fw, int fh, int to, int tw, int th) {
        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, from);
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, to);
        GL30.glBlitFramebuffer(0, 0, fw, fh, 0, 0, tw, th, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_LINEAR);
    }

    public static void apply(int x, int y, int width, int height, int radius, int depth) {
        var main = MinecraftClient.getInstance().getFramebuffer();
        int sw = main.textureWidth;
        int sh = main.textureHeight;
        resize(sw, sh);
        int last = Math.min(LEVELS - 1, depth);

        copy(main.fbo, sw, sh, fbo[0], w[0], h[0]);
        for (int i = 1; i <= last; i++) copy(fbo[i - 1], w[i - 1], h[i - 1], fbo[i], w[i], h[i]);
        for (int i = last; i > 0; i--) copy(fbo[i], w[i], h[i], fbo[i - 1], w[i - 1], h[i - 1]);

        // Copy back only the rounded area, one row at a time near the corners
        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, fbo[0]);
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, main.fbo);
        int r = Math.min(radius, Math.min(width, height) / 2);
        strip(sh, x, y + r, width, height - 2 * r);
        for (int i = 0; i < r; i++) {
            double dy = r - i - 0.5;
            int inset = (int) Math.ceil(r - Math.sqrt(r * r - dy * dy));
            strip(sh, x + inset, y + i, width - 2 * inset, 1);
            strip(sh, x + inset, y + height - i - 1, width - 2 * inset, 1);
        }
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, main.fbo);
    }

    private static void strip(int screenHeight, int x, int y, int width, int height) {
        if (width <= 0 || height <= 0) return;
        int bottom = screenHeight - y - height;
        GL30.glBlitFramebuffer(x, bottom, x + width, bottom + height, x, bottom, x + width, bottom + height,
                GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST);
    }
}
