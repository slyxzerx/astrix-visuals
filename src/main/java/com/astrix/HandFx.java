package com.astrix;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.util.Arm;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;

/** Item in hand: smooth offsets, dragging it in chat, and the shader and outline over it. */
public final class HandFx {
    public static final String[] SHADERS = {"Градиент", "Галактика", "Волны", "Пульс", "Радуга", "Пламя"};

    /** Item under the mouse while chat is open: 0 none, 1 main hand, 2 off hand. */
    public static int hover;
    private static int dragging;
    private static double lastX, lastY;

    private static final float[][] smooth = {{0.5f, 0.5f, 0.5f, 0.5f}, {0.5f, 0.5f, 0.5f, 0.5f}};
    private static final long[] stamp = new long[2];

    private static int program, vao, depth;
    /** Depth pictures of the hand from the last moments, for the trail. */
    private static final int[] past = new int[4];
    private static int newest;
    private static long pastStamp;
    private static boolean broken;

    /** X, Y, Z and size (0..1) of one hand, eased towards the settings. */
    public static float[] offsets(boolean off) {
        int hand = off ? 1 : 0;
        long now = System.nanoTime();
        float step = 1f - (float) Math.exp(-(now - stamp[hand]) / 7.0e7);
        stamp[hand] = now;
        for (int i = 0; i < 4; i++) {
            float wanted = Config.num("hand." + (hand * 4 + i), 0.5f);
            smooth[hand][i] += (wanted - smooth[hand][i]) * step;
        }
        return smooth[hand];
    }

    public static boolean startDrag(double mouseX, double mouseY) {
        if (!Config.flag("hand") || hover == 0) return false;
        dragging = hover;
        lastX = mouseX;
        lastY = mouseY;
        return true;
    }

    public static void drag(double mouseX, double mouseY, int screenHeight) {
        if (dragging == 0) return;
        var player = MinecraftClient.getInstance().player;
        if (player == null) return;
        boolean off = dragging == 2;
        float side = (player.getMainArm() == Arm.RIGHT) != off ? 1f : -1f;
        String x = "hand." + (off ? 4 : 0);
        String y = "hand." + (off ? 5 : 1);
        Config.set(x, clamp(Config.num(x, 0.5f) + side * (float) ((mouseX - lastX) / screenHeight) * 0.5f));
        Config.set(y, clamp(Config.num(y, 0.5f) - (float) ((mouseY - lastY) / screenHeight) * 0.5f));
        lastX = mouseX;
        lastY = mouseY;
    }

    public static boolean stopDrag() {
        if (dragging == 0) return false;
        dragging = 0;
        Config.save();
        return true;
    }

    private static float clamp(float v) {
        return Math.max(0f, Math.min(1f, v));
    }

    /** Called before the hand is drawn, so that afterwards the depth buffer holds only the hand. */
    public static void before() {
        if (Config.flag("hand")) GL11.glClear(GL11.GL_DEPTH_BUFFER_BIT);
    }

    /** Called right after the hand is drawn. */
    public static void after() {
        hover = dragging;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (broken || !Config.flag("hand") || mc.player == null || !mc.options.getPerspective().isFirstPerson()) return;
        boolean main = !mc.player.getMainHandStack().isEmpty();
        boolean off = !mc.player.getOffHandStack().isEmpty();
        if (!main && !off) return;

        boolean editing = mc.currentScreen instanceof ChatScreen;
        boolean fill = Config.flag("handShader");
        boolean outline = Config.flag("handOutline");
        boolean trail = Config.flag("handTrail");
        if (!editing && !fill && !outline && !trail) return;

        var frame = mc.getFramebuffer();
        int width = frame.textureWidth;
        int height = frame.textureHeight;
        boolean right = mc.player.getMainArm() == Arm.RIGHT;
        // An empty main hand shows the bare arm: keep the effect on the other half of the screen
        float minX = 0f, maxX = 1f;
        if (!main) {
            if (right) maxX = 0.5f;
            else minX = 0.5f;
        }
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, frame.fbo);
        if (editing && dragging == 0) hover = pick(mc, width, height, main, off, right, minX, maxX);
        if (program == 0 && !compile()) return;

        int previousVao = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
        GlStateManager._activeTexture(GL13.GL_TEXTURE0);
        GlStateManager._bindTexture(depth);
        GL11.glCopyTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_DEPTH_COMPONENT, 0, 0, width, height, 0);

        if (trail && System.currentTimeMillis() - pastStamp > 45) {
            pastStamp = System.currentTimeMillis();
            newest = (newest + 1) % past.length;
            GlStateManager._bindTexture(past[newest]);
            GL11.glCopyTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_DEPTH_COMPONENT, 0, 0, width, height, 0);
        }
        // Oldest first on units 1..4
        for (int i = 0; i < past.length; i++) {
            GlStateManager._activeTexture(GL13.GL_TEXTURE0 + 1 + i);
            GlStateManager._bindTexture(past[(newest + 1 + i) % past.length]);
        }
        GlStateManager._activeTexture(GL13.GL_TEXTURE0);

        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        GlStateManager._glUseProgram(program);
        GL30.glBindVertexArray(vao);

        float hue = Config.num("handHue", Config.hue);
        int color = Config.text("handfx.rgb", "").isEmpty() ? java.awt.Color.HSBtoRGB(hue, 0.6f, 1f) : Config.colorOf("handfx");
        float pulse = 0.7f + 0.3f * (float) Math.sin(System.currentTimeMillis() / 220.0);
        float thick = (2f + Config.num("handWidth", 0.4f) * 10f) * height / 1080f;
        u1i("depthTex", 0);
        GL20.glUniform2f(at("texel"), 1f / width, 1f / height);
        GL20.glUniform3f(at("color"), (color >> 16 & 255) / 255f, (color >> 8 & 255) / 255f, (color & 255) / 255f);
        u1f("time", System.currentTimeMillis() % 600000 / 1000f * (0.2f + Config.num("handShaderSpeed", 0.5f) * 1.6f));
        for (int i = 0; i < past.length; i++) u1i("past" + i, i + 1);
        u1i("trailOn", trail ? 1 : 0);
        u1i("only", Config.flag("handOnly") ? 1 : 0);
        u1f("strength", 0.15f + Config.num("handAlpha", 0.5f) * 0.7f);
        u1f("thick", Math.max(1.5f, thick));
        u1f("glowAlpha", editing ? pulse : 0.9f);
        u1f("minX", minX);
        u1f("maxX", maxX);
        u1i("style", (int) Config.num("handShader.style", 0));
        u1i("fillOn", fill ? 1 : 0);
        u1i("outlineOn", outline || editing ? 1 : 0);
        GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, 3);

        GL30.glBindVertexArray(previousVao);
        GlStateManager._glUseProgram(0);
        for (int i = 0; i < past.length; i++) {
            GlStateManager._activeTexture(GL13.GL_TEXTURE0 + 1 + i);
            GlStateManager._bindTexture(0);
        }
        GlStateManager._activeTexture(GL13.GL_TEXTURE0);
        GlStateManager._bindTexture(0);
        RenderSystem.disableBlend();
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
    }

    private static int pick(MinecraftClient mc, int width, int height, boolean main, boolean off, boolean right, float minX, float maxX) {
        var window = mc.getWindow();
        int x = (int) (mc.mouse.getX() * width / Math.max(1, window.getWidth()));
        int y = height - 1 - (int) (mc.mouse.getY() * height / Math.max(1, window.getHeight()));
        if (x < minX * width || x >= maxX * width || x < 0 || y < 0 || x >= width || y >= height) return 0;
        float[] value = {1f};
        GL11.glReadPixels(x, y, 1, 1, GL11.GL_DEPTH_COMPONENT, GL11.GL_FLOAT, value);
        if (value[0] >= 0.99999f) return 0;
        if (!off) return 1;
        if (!main) return 2;
        return (x > width / 2) == right ? 1 : 2;
    }

    private static int at(String name) {
        return GL20.glGetUniformLocation(program, name);
    }

    private static void u1i(String name, int v) {
        GL20.glUniform1i(at(name), v);
    }

    private static void u1f(String name, float v) {
        GL20.glUniform1f(at(name), v);
    }

    private static boolean compile() {
        int vertex = shader(GL20.GL_VERTEX_SHADER, VERTEX);
        int fragment = shader(GL20.GL_FRAGMENT_SHADER, FRAGMENT);
        int made = GL20.glCreateProgram();
        GL20.glAttachShader(made, vertex);
        GL20.glAttachShader(made, fragment);
        GL20.glLinkProgram(made);
        GL20.glDeleteShader(vertex);
        GL20.glDeleteShader(fragment);
        if (GL20.glGetProgrami(made, GL20.GL_LINK_STATUS) == 0) {
            System.err.println("Astrix: hand shader failed: " + GL20.glGetProgramInfoLog(made));
            GL20.glDeleteProgram(made);
            broken = true;
            return false;
        }
        program = made;
        vao = GL30.glGenVertexArrays();
        depth = GlStateManager._genTexture();
        GlStateManager._activeTexture(GL13.GL_TEXTURE0);
        GlStateManager._bindTexture(depth);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
        float[] far = {1f};
        for (int i = 0; i < past.length; i++) {
            past[i] = GlStateManager._genTexture();
            GlStateManager._bindTexture(past[i]);
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL30.GL_DEPTH_COMPONENT24, 1, 1, 0, GL11.GL_DEPTH_COMPONENT, GL11.GL_FLOAT, far);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
        }
        GlStateManager._bindTexture(0);
        return true;
    }

    private static int shader(int type, String source) {
        int id = GL20.glCreateShader(type);
        GL20.glShaderSource(id, source);
        GL20.glCompileShader(id);
        if (GL20.glGetShaderi(id, GL20.GL_COMPILE_STATUS) == 0) {
            System.err.println("Astrix: hand shader: " + GL20.glGetShaderInfoLog(id));
        }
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
            uniform sampler2D depthTex;
            uniform vec2 texel;
            uniform vec3 color;
            uniform float time, strength, thick, glowAlpha, minX, maxX;
            uniform int style, fillOn, outlineOn, trailOn, only;
            uniform sampler2D past0, past1, past2, past3;
            in vec2 uv;
            out vec4 frag;

            bool hand(vec2 p) {
                return p.x >= minX && p.x <= maxX && texture(depthTex, p).r < 0.99999;
            }

            float hash(vec2 p) {
                return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453);
            }

            float noise(vec2 p) {
                vec2 i = floor(p), f = fract(p);
                f = f * f * (3.0 - 2.0 * f);
                return mix(mix(hash(i), hash(i + vec2(1, 0)), f.x), mix(hash(i + vec2(0, 1)), hash(i + vec2(1, 1)), f.x), f.y);
            }

            void main() {
                vec2 q = uv * vec2(texel.y / texel.x, 1.0);
                if (hand(uv)) {
                    if (fillOn == 0 && only == 0) discard;
                    vec3 c = color;
                    float a = strength;
                    if (style == 0) {
                        c = mix(color, color.brg, 0.5 + 0.5 * sin((q.x + q.y) * 9.0 - time * 2.0));
                    } else if (style == 1) {
                        float n = noise(q * 9.0 + time * 0.3) * 0.65 + noise(q * 23.0 - time * 0.5) * 0.35;
                        float star = step(0.985, hash(floor(q * 220.0))) * (0.5 + 0.5 * sin(time * 4.0 + q.x * 90.0));
                        c = mix(color * 0.25, color, n) + vec3(star);
                    } else if (style == 2) {
                        float w = pow(0.5 + 0.5 * sin(q.y * 60.0 + sin(q.x * 20.0 + time * 2.0) * 3.0 - time * 3.0), 3.0);
                        c = mix(color * 0.5, vec3(1.0), w * 0.6);
                    } else if (style == 3) {
                        a *= 0.45 + 0.55 * (0.5 + 0.5 * sin(time * 3.5));
                    } else if (style == 4) {
                        c = 0.55 + 0.45 * cos(6.2831 * (q.x + q.y - time * 0.25) + vec3(0.0, 2.1, 4.2));
                    } else {
                        float n = noise(vec2(q.x * 24.0, q.y * 12.0 - time * 3.0));
                        c = mix(color, vec3(1.0, 0.85, 0.3), n * n);
                        a *= 0.5 + n;
                    }
                    frag = vec4(c, only == 1 ? 1.0 : clamp(a, 0.0, 1.0));
                    return;
                }
                float ghost = 0.0;
                if (trailOn == 1 && uv.x >= minX && uv.x <= maxX) {
                    if (texture(past0, uv).r < 0.99999) ghost = 0.10;
                    if (texture(past1, uv).r < 0.99999) ghost = 0.17;
                    if (texture(past2, uv).r < 0.99999) ghost = 0.25;
                    if (texture(past3, uv).r < 0.99999) ghost = 0.34;
                }
                if (outlineOn == 1) for (int ring = 1; ring <= 4; ring++) {
                    float d = thick * float(ring) / 4.0;
                    for (int i = 0; i < 16; i++) {
                        float angle = float(i) * 0.3926991;
                        if (hand(uv + vec2(cos(angle), sin(angle)) * d * texel)) {
                            float fade = 1.0 - float(ring - 1) / 4.0;
                            frag = vec4(mix(color, vec3(1.0), ring == 1 ? 0.35 : 0.0), fade * glowAlpha);
                            return;
                        }
                    }
                }
                if (ghost > 0.0) {
                    frag = vec4(color, ghost);
                    return;
                }
                discard;
            }
            """;
}
