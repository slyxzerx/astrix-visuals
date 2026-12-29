package com.astrix;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;

/** Softly blurs the world beyond a chosen distance. */
final class FogBlur {
    private static int program, vao, color, depth;

    static void register() {
        WorldRenderEvents.LAST.register(FogBlur::render);
    }

    private static void render(WorldRenderContext context) {
        if (!Config.flag("fogBlur")) return;
        if (program == 0) create();
        if (program <= 0) return;
        var frame = MinecraftClient.getInstance().getFramebuffer();
        int w = frame.textureWidth, h = frame.textureHeight;
        Matrix4f projection = context.projectionMatrix();
        int previous = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);

        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, frame.fbo);
        GlStateManager._activeTexture(GL13.GL_TEXTURE1);
        GlStateManager._bindTexture(depth);
        GL11.glCopyTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_DEPTH_COMPONENT, 0, 0, w, h, 0);
        GlStateManager._activeTexture(GL13.GL_TEXTURE0);
        GlStateManager._bindTexture(color);
        GL11.glCopyTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGB, 0, 0, w, h, 0);

        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.disableBlend();
        GlStateManager._glUseProgram(program);
        GL30.glBindVertexArray(vao);
        GL20.glUniform1i(GL20.glGetUniformLocation(program, "colorTex"), 0);
        GL20.glUniform1i(GL20.glGetUniformLocation(program, "depthTex"), 1);
        GL20.glUniform2f(GL20.glGetUniformLocation(program, "texel"), 1f / w, 1f / h);
        GL20.glUniform2f(GL20.glGetUniformLocation(program, "proj"), projection.m22(), projection.m32());
        GL20.glUniform1f(GL20.glGetUniformLocation(program, "start"), 16f + Features.value("fogBlur", 0) * 112f);
        GL20.glUniform1f(GL20.glGetUniformLocation(program, "radius"), (2f + Features.value("fogBlur", 1) * 12f) * h / 1080f);
        GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, 3);

        GL30.glBindVertexArray(previous);
        GlStateManager._glUseProgram(0);
        GlStateManager._bindTexture(0);
        GlStateManager._activeTexture(GL13.GL_TEXTURE1);
        GlStateManager._bindTexture(0);
        GlStateManager._activeTexture(GL13.GL_TEXTURE0);
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
    }

    private static void create() {
        int made = GL20.glCreateProgram();
        for (int type : new int[]{GL20.GL_VERTEX_SHADER, GL20.GL_FRAGMENT_SHADER}) {
            int shader = GL20.glCreateShader(type);
            GL20.glShaderSource(shader, type == GL20.GL_VERTEX_SHADER ? VERTEX : FRAGMENT);
            GL20.glCompileShader(shader);
            GL20.glAttachShader(made, shader);
            GL20.glDeleteShader(shader);
        }
        GL20.glLinkProgram(made);
        if (GL20.glGetProgrami(made, GL20.GL_LINK_STATUS) == 0) {
            System.err.println("Astrix: fog blur failed: " + GL20.glGetProgramInfoLog(made));
            program = -1;
            return;
        }
        program = made;
        vao = GL30.glGenVertexArrays();
        color = texture();
        depth = texture();
    }

    private static int texture() {
        int id = GlStateManager._genTexture();
        GlStateManager._bindTexture(id);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, 0x812F);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, 0x812F);
        GlStateManager._bindTexture(0);
        return id;
    }

    private static final String VERTEX = """
            #version 150
            out vec2 uv;
            void main() {
                vec2 p = vec2(float((gl_VertexID << 1) & 2), float(gl_VertexID & 2));
                uv = p;
                gl_Position = vec4(p * 2.0 - 1.0, 0.0, 1.0);
            }
            """;

    private static final String FRAGMENT = """
            #version 150
            uniform sampler2D colorTex, depthTex;
            uniform vec2 texel, proj;
            uniform float start, radius;
            in vec2 uv;
            out vec4 frag;
            void main() {
                float z = texture(depthTex, uv).r;
                if (z >= 0.999999) discard;
                float distance = proj.y / (z * 2.0 - 1.0 + proj.x);
                float amount = smoothstep(start, start + 24.0, distance);
                if (amount <= 0.0) discard;
                vec3 sum = texture(colorTex, uv).rgb;
                for (int i = 1; i <= 32; i++) {
                    float r = sqrt(float(i) / 32.0) * radius * amount;
                    float a = float(i) * 2.39996;
                    sum += texture(colorTex, uv + vec2(cos(a), sin(a)) * r * texel).rgb;
                }
                frag = vec4(sum / 33.0, 1.0);
            }
            """;
}
