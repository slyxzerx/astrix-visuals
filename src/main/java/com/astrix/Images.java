package com.astrix;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/** Logo and avatar, shrunk to the exact pixel size they are shown at. */
public final class Images {
    private static final Map<String, Identifier> CACHE = new HashMap<>();
    private static BufferedImage logo;
    private static final Map<String, BufferedImage> ICONS = new HashMap<>();
    private static BufferedImage avatar;
    private static String avatarPath = "";
    private static int version;

    private static BufferedImage logo() {
        if (logo == null) {
            try (InputStream in = Images.class.getResourceAsStream("/assets/astrix/textures/logo.png")) {
                logo = ImageIO.read(in);
            } catch (IOException | IllegalArgumentException e) {
                logo = new BufferedImage(8, 8, BufferedImage.TYPE_INT_ARGB);
            }
        }
        return logo;
    }

    private static BufferedImage avatar() {
        if (!avatarPath.equals(Config.avatar)) {
            avatarPath = Config.avatar;
            version++;
            try {
                avatar = avatarPath.isEmpty() ? null : ImageIO.read(new File(avatarPath));
            } catch (IOException e) {
                avatar = null;
            }
        }
        return avatar;
    }

    private static String artPath = "";
    private static BufferedImage art;
    private static int artVersion;

    public static void art(DrawContext c, String path, int x, int y, int size, float scale) {
        if (!path.equals(artPath)) {
            artPath = path;
            CACHE.entrySet().removeIf(e -> {
                if (!e.getKey().startsWith("art")) return false;
                MinecraftClient.getInstance().getTextureManager().destroyTexture(e.getValue());
                return true;
            });
            artVersion++;
            try {
                art = ImageIO.read(new File(path));
            } catch (IOException e) {
                art = null;
            }
        }
        int corner = Math.round(Draw.rounding() * 10);
        draw(c, "art" + artVersion + "r" + corner, art == null ? new BufferedImage(8, 8, BufferedImage.TYPE_INT_ARGB) : art,
                false, x, y, size, scale, -1);
    }

    public static void icon(DrawContext c, String name, int x, int y, int size, float scale, int color) {
        BufferedImage image = ICONS.computeIfAbsent(name, n -> {
            try (InputStream in = Images.class.getResourceAsStream("/assets/astrix/textures/ui/" + n + ".png")) {
                return ImageIO.read(in);
            } catch (IOException | IllegalArgumentException e) {
                return new BufferedImage(8, 8, BufferedImage.TYPE_INT_ARGB);
            }
        });
        draw(c, "icon_" + name, image, false, x, y, size, scale, color);
    }

    public static void logo(DrawContext c, int x, int y, int size, float scale) {
        draw(c, "logo", logo(), false, x, y, size, scale, Config.accent());
    }

    public static void avatar(DrawContext c, int x, int y, int size) {
        avatar(c, x, y, size, 1f);
    }

    public static void avatar(DrawContext c, int x, int y, int size, float scale) {
        BufferedImage image = avatar();
        if (image == null) draw(c, "logo", logo(), false, x, y, size, scale, Config.accent());
        else draw(c, "avatar" + version, image, true, x, y, size, scale, -1);
    }

    private static void draw(DrawContext c, String key, BufferedImage source, boolean circle, int x, int y, int size, float scale, int color) {
        MinecraftClient mc = MinecraftClient.getInstance();
        int pixels = Math.max(8, (int) Math.round(size * scale * mc.getWindow().getScaleFactor()));
        Identifier id = CACHE.get(key + "_" + pixels);
        if (id == null) {
            BufferedImage small = shrink(source, pixels);
            NativeImage image = new NativeImage(pixels, pixels, true);
            for (int py = 0; py < pixels; py++) {
                for (int px = 0; px < pixels; px++) {
                    int argb = small.getRGB(px, py);
                    if (key.startsWith("art")) {
                        double radius = pixels * 0.45 * Integer.parseInt(key.substring(key.lastIndexOf('r') + 1)) / 10.0;
                        double dx = Math.max(0, Math.max(radius - px - 0.5, px + 0.5 - (pixels - radius)));
                        double dy = Math.max(0, Math.max(radius - py - 0.5, py + 0.5 - (pixels - radius)));
                        double edge = radius - Math.hypot(dx, dy) + 0.5;
                        int alpha = (int) ((argb >>> 24) * Math.max(0, Math.min(1, edge)));
                        argb = (alpha << 24) | (argb & 0xFFFFFF);
                    }
                    if (circle) {
                        double edge = pixels / 2.0 - Math.hypot(px + 0.5 - pixels / 2.0, py + 0.5 - pixels / 2.0);
                        int alpha = (int) ((argb >>> 24) * Math.max(0, Math.min(1, edge)));
                        argb = (alpha << 24) | (argb & 0xFFFFFF);
                    }
                    image.setColorArgb(px, py, argb);
                }
            }
            id = Identifier.of("astrix", "dynamic/" + key + "_" + pixels);
            mc.getTextureManager().registerTexture(id, new NativeImageBackedTexture(image));
            CACHE.put(key + "_" + pixels, id);
        }
        color = ((int) ((color >>> 24) * Draw.alpha) << 24) | (color & 0xFFFFFF);
        c.drawTexture(RenderLayer::getGuiTextured, id, x, y, 0f, 0f, size, size, pixels, pixels, pixels, pixels, color);
    }

    private static BufferedImage shrink(BufferedImage source, int target) {
        BufferedImage current = source;
        while (true) {
            int next = Math.max(target, current.getWidth() / 2);
            BufferedImage out = new BufferedImage(next, next == target ? target : Math.max(target, current.getHeight() / 2), BufferedImage.TYPE_INT_ARGB);
            var g = out.createGraphics();
            g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(current, 0, 0, out.getWidth(), out.getHeight(), null);
            g.dispose();
            current = out;
            if (out.getWidth() == target && out.getHeight() == target) return out;
        }
    }
}
