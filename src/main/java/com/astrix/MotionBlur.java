package com.astrix;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.ShaderProgramKeys;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

import java.nio.ByteBuffer;

/** Mixes the previous frame over the current one, before the HUD is drawn. */
public final class MotionBlur {
    private static int texture, buffer, width, height;
    private static boolean filled;

    public static void apply() {
        if (!Config.flag("motionBlur")) {
            filled = false;
            return;
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        var main = mc.getFramebuffer();
        if (main.textureWidth != width || main.textureHeight != height) resize(main.textureWidth, main.textureHeight);

        if (filled) {
            float w = mc.getWindow().getScaledWidth();
            float h = mc.getWindow().getScaledHeight();
            float alpha = 0.25f + Features.value("motionBlur", 0) * 0.55f;
            RenderSystem.disableDepthTest();
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.setShaderTexture(0, texture);
            RenderSystem.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);
            var quad = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
            quad.vertex(0, 0, 0).texture(0, 1).color(1f, 1f, 1f, alpha);
            quad.vertex(0, h, 0).texture(0, 0).color(1f, 1f, 1f, alpha);
            quad.vertex(w, h, 0).texture(1, 0).color(1f, 1f, 1f, alpha);
            quad.vertex(w, 0, 0).texture(1, 1).color(1f, 1f, 1f, alpha);
            BufferRenderer.drawWithGlobalProgram(quad.end());
            RenderSystem.disableBlend();
            RenderSystem.enableDepthTest();
        }
        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, main.fbo);
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, buffer);
        GL30.glBlitFramebuffer(0, 0, width, height, 0, 0, width, height, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST);
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, main.fbo);
        filled = true;
    }

    private static void resize(int w, int h) {
        if (buffer != 0) {
            GL30.glDeleteFramebuffers(buffer);
            GlStateManager._deleteTexture(texture);
        }
        width = w;
        height = h;
        filled = false;
        texture = GlStateManager._genTexture();
        GlStateManager._bindTexture(texture);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGB8, w, h, 0, GL11.GL_RGB, GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
        buffer = GL30.glGenFramebuffers();
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, buffer);
        GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, texture, 0);
        GlStateManager._bindTexture(0);
    }
}
