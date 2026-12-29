package com.astrix;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.font.FontRenderContext;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.LinkedHashMap;
import java.util.Map;

/** Smooth text: every string is drawn by Java at the exact pixel size of the screen. */
final class Fonts {
    private record Entry(Identifier id, int width, int height, int pad) {}

    private static final Map<String, Entry> CACHE = new LinkedHashMap<>(128, 0.75f, true);
    private static final FontRenderContext CONTEXT = new FontRenderContext(null, true, true);
    private static Font base;
    private static final Font FALLBACK = new Font(Font.SANS_SERIF, Font.PLAIN, 1);
    private static int next;

    private static Font base() {
        if (base == null) {
            try (InputStream in = Fonts.class.getResourceAsStream("/assets/astrix/font/ui.ttf")) {
                base = Font.createFont(Font.TRUETYPE_FONT, in);
            } catch (Exception e) {
                System.err.println("Astrix: font not loaded: " + e.getMessage());
                base = FALLBACK;
            }
        }
        return base;
    }

    /** Walks the string char by char, using a system font for symbols ours does not have. */
    private static float run(Graphics2D g, String s, float size, float x, float y) {
        Font main = base().deriveFont(size);
        Font other = FALLBACK.deriveFont(size);
        int start = 0;
        while (start < s.length()) {
            boolean ours = main.canDisplay(s.charAt(start));
            int end = start + 1;
            while (end < s.length() && main.canDisplay(s.charAt(end)) == ours) end++;
            Font font = ours ? main : other;
            String part = s.substring(start, end);
            if (g != null) {
                g.setFont(font);
                g.drawString(part, x, y);
            }
            x += (float) font.getStringBounds(part, CONTEXT).getWidth();
            start = end;
        }
        return x;
    }

    static int width(String s, float scale) {
        return (int) Math.ceil(run(null, s, 9f * scale, 0, 0) / scale);
    }

    static void draw(DrawContext c, String s, float x, float y, float scale, int color, boolean glow) {
        if (s.isEmpty() || (color >>> 24) < 4) return;
        // Quarter pixel steps keep animations from filling the cache
        float q = Math.max(1f, Math.round(scale * 4) / 4f);
        Entry e = CACHE.computeIfAbsent((glow ? "g" : "t") + q + ":" + s, key -> create(s, q, glow));
        c.getMatrices().push();
        c.getMatrices().scale(1 / q, 1 / q, 1f);
        int px = Math.round(x * q) - e.pad;
        int py = Math.round(y * q) - Math.round(2 * q) - e.pad;
        c.drawTexture(RenderLayer::getGuiTextured, e.id, px, py, 0f, 0f, e.width, e.height, e.width, e.height, e.width, e.height, color);
        c.getMatrices().pop();
    }

    private static Entry create(String s, float q, boolean glow) {
        int pad = glow ? Math.round(3 * q) : 2;
        int w = (int) Math.ceil(run(null, s, 9f * q, 0, 0)) + pad * 2;
        int h = Math.round(13 * q) + pad * 2;
        BufferedImage picture = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = picture.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g.setColor(java.awt.Color.WHITE);
        run(g, s, 9f * q, pad, pad + 9 * q);
        g.dispose();
        int[] alpha = new int[w * h];
        for (int i = 0; i < alpha.length; i++) alpha[i] = picture.getRGB(i % w, i / w) >>> 24;
        if (glow) {
            int radius = Math.max(1, Math.round(q));
            for (int pass = 0; pass < 3; pass++) alpha = blur(blur(alpha, w, h, radius, 1), w, h, radius, w);
        }
        NativeImage image = new NativeImage(w, h, true);
        for (int i = 0; i < alpha.length; i++) {
            int a = glow ? Math.min(255, alpha[i] * 2) : alpha[i];
            image.setColorArgb(i % w, i / w, a << 24 | 0xFFFFFF);
        }
        Identifier id = Identifier.of("astrix", "text/" + next++);
        NativeImageBackedTexture texture = new NativeImageBackedTexture(image);
        MinecraftClient.getInstance().getTextureManager().registerTexture(id, texture);
        texture.setFilter(true, false);
        return new Entry(id, w, h, pad);
    }

    private static int[] blur(int[] in, int w, int h, int radius, int step) {
        int[] out = new int[in.length];
        for (int i = 0; i < in.length; i++) {
            int sum = 0;
            for (int k = -radius; k <= radius; k++) {
                int j = i + k * step;
                if (j >= 0 && j < in.length && (step != 1 || j / w == i / w)) sum += in[j];
            }
            out[i] = sum / (radius * 2 + 1);
        }
        return out;
    }

    /** Frees old strings; called between frames so nothing queued for drawing is deleted. */
    static void trim() {
        var entries = CACHE.values().iterator();
        while (CACHE.size() > 400 && entries.hasNext()) {
            MinecraftClient.getInstance().getTextureManager().destroyTexture(entries.next().id);
            entries.remove();
        }
    }
}
