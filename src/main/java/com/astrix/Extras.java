package com.astrix;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.CloudRenderMode;
import net.minecraft.client.option.SimpleOption;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.util.Identifier;

/** Things applied every tick: options, time, weather, night vision, sprint and textures. */
public final class Extras {
    private static int hitColor;

    public static void tick(MinecraftClient client) {
        var o = client.options;
        zero("noShake", o.getDamageTiltStrength());
        zero("noNausea", o.getDistortionEffectScale());
        zero("noSpeed", o.getFovEffectScale());
        zero("noDarkness", o.getDarknessEffectScale());
        fullGlint(o.getGlintStrength());
        swap("noShake", "bob", o.getBobView(), false);
        swap("optimize", "shadows", o.getEntityShadows(), false);
        swap("optimize", "clouds", o.getCloudRenderMode());

        ClientWorld world = client.world;
        if (world != null) {
            if (Config.flag("time")) world.getLevelProperties().setTimeOfDay((long) (Features.value("time", 0) * 23999));
            // Own weather particles replace the server's rain while switched on
            if (Config.flag("weather")) world.setRainGradient(0f);
        }
        hurtColor(client);

        if (client.player == null) return;
        if (Config.flag("autoSprint") && !o.getSprintToggled().getValue() && o.forwardKey.isPressed()) o.sprintKey.setPressed(true);
        StatusEffectInstance vision = client.player.getStatusEffect(StatusEffects.NIGHT_VISION);
        boolean ours = vision != null && !vision.shouldShowIcon();
        if (Config.flag("fullBright")) {
            if (vision == null || ours && vision.getDuration() < 600) {
                client.player.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION, 1200, 0, false, false, false));
            }
        } else if (ours) {
            client.player.removeStatusEffect(StatusEffects.NIGHT_VISION);
        }
    }

    /** The game's own glint strength would otherwise fade the custom pattern away. */
    private static void fullGlint(SimpleOption<Double> option) {
        if (Config.flag("enchant")) {
            if (Config.num("glintWas", -1) < 0) {
                Config.set("glintWas", option.getValue().floatValue());
                Config.save();
            }
            option.setValue(1.0);
        } else if (Config.num("glintWas", -1) >= 0) {
            option.setValue((double) Config.num("glintWas", 0.75f));
            Config.set("glintWas", -1);
            Config.save();
        }
    }

    private static void zero(String key, SimpleOption<Double> option) {
        String saved = key + "Was";
        if (Config.flag(key)) {
            if (Config.num(saved, -1) < 0) {
                Config.set(saved, option.getValue().floatValue());
                Config.save();
            }
            option.setValue(0.0);
        } else if (Config.num(saved, -1) >= 0) {
            option.setValue((double) Config.num(saved, 1));
            Config.set(saved, -1);
            Config.save();
        }
    }

    private static void swap(String key, String name, SimpleOption<Boolean> option, boolean value) {
        String saved = name + "Was";
        if (Config.flag(key)) {
            if (option.getValue() != value) {
                Config.set(saved, 1);
                option.setValue(value);
                Config.save();
            }
        } else if (Config.num(saved, 0) == 1) {
            option.setValue(!value);
            Config.set(saved, 0);
            Config.save();
        }
    }

    private static void swap(String key, String name, SimpleOption<CloudRenderMode> option) {
        String saved = name + "Was";
        if (Config.flag(key)) {
            if (option.getValue() != CloudRenderMode.OFF) {
                Config.set(saved, option.getValue().ordinal());
                option.setValue(CloudRenderMode.OFF);
                Config.save();
            }
        } else if (Config.num(saved, -1) >= 0) {
            option.setValue(CloudRenderMode.values()[(int) Config.num(saved, 0)]);
            Config.set(saved, -1);
            Config.save();
        }
    }

    private static final NativeImageBackedTexture[] glints = new NativeImageBackedTexture[2];
    private static long glintFrame;

    /** Redraws both glint textures twenty times a second. */
    static void enchant(MinecraftClient client) {
        String[] names = {"item", "entity"};
        if (!Config.flag("enchant")) {
            if (glints[0] == null) return;
            for (int i = 0; i < 2; i++) {
                client.getTextureManager().destroyTexture(Identifier.ofVanilla("textures/misc/enchanted_glint_" + names[i] + ".png"));
                glints[i] = null;
            }
            return;
        }
        long now = System.currentTimeMillis();
        if (now - glintFrame < 50) return;
        glintFrame = now;
        int size = 128;
        int style = Features.style("enchant");
        float strength = 0.25f + Features.value("enchant", 0);
        float hue = Config.hueOf("enchant");
        double t = now % 1000000 / 1000.0 * (0.2 + Features.value("enchant", 1) * 2);
        int[][] pixels = new int[2][size * size];
        // A soft base colour keeps the whole item tinted, even between the bright parts
        int base = java.awt.Color.HSBtoRGB(hue, 0.7f, Math.min(0.6f, 0.38f * strength));
        for (int layer = 0; layer < 2; layer++) {
            // Armour shows only a small window of its texture, so its pattern is four times denser
            int dense = layer == 1 ? 4 : 1;
            for (int y = 0; y < size; y++) {
                for (int x = 0; x < size; x++) {
                    int p = pixel(style, x * dense * Math.PI * 2 / size, y * dense * Math.PI * 2 / size, strength, hue, t);
                    pixels[layer][y * size + x] = 0xFF000000 | Math.max(p & 0xFF0000, base & 0xFF0000)
                            | Math.max(p & 0xFF00, base & 0xFF00) | Math.max(p & 0xFF, base & 0xFF);
                }
            }
        }
        for (int i = 0; i < 2; i++) {
            boolean fresh = glints[i] == null;
            if (fresh) glints[i] = new NativeImageBackedTexture(new NativeImage(size, size, true));
            NativeImage image = glints[i].getImage();
            for (int p = 0; p < size * size; p++) image.setColorArgb(p % size, p / size, pixels[i][p]);
            if (fresh) {
                client.getTextureManager().registerTexture(Identifier.ofVanilla("textures/misc/enchanted_glint_" + names[i] + ".png"), glints[i]);
                glints[i].setFilter(true, false);
            }
            glints[i].upload();
        }
    }

    private static double frac(double v) {
        return v - Math.floor(v);
    }

    /** One pixel of the glint; every pattern repeats seamlessly (a and b run over a full turn). */
    private static int pixel(int style, double a, double b, float strength, float hue, double t) {
        if (style >= 9) {
            int cells = style == 12 ? 6 : 4;
            double u = a / (Math.PI * 2) * cells, w = b / (Math.PI * 2) * cells;
            double seed = frac(Math.sin(Math.floor(u) * 127.1 + (style == 12 ? 0 : Math.floor(w) * 311.7)) * 43758.5453);
            double d = Math.hypot(frac(u) - 0.5, frac(w) - 0.5);
            double v = switch (style) {
                case 9 -> Math.pow(0.5 + 0.5 * Math.sin(a * 6 + b * 6 - t * 5), 6);
                case 10 -> d < 0.5 ? Math.pow(Math.max(0, Math.cos(d * 22 - t * 5)), 6) : 0;
                case 11 -> {
                    double r = frac(t * 0.5 + seed);
                    yield Math.max(0, 1 - Math.abs(d - r * 0.45) * 14) * (1 - r);
                }
                default -> Math.exp(-Math.pow(frac(u) - 0.5, 2) * 40)
                        * Math.pow(frac(b / (Math.PI * 2) - t * (0.25 + seed * 0.4) + seed), 5) * 1.5;
            };
            float brightness = (float) Math.max(0, Math.min(1, v * strength));
            return java.awt.Color.HSBtoRGB(hue, 0.6f, brightness) | 0xFF000000;
        }
        a += t * 0.9;
        b += t * 0.55;
        double v;
        float saturation = 0.55f;
        switch (style) {
            case 0 -> v = Math.pow(Math.abs(Math.sin(a * 2 + b * 3 + Math.sin(a * 3) * 2)), 4);
            case 1 -> v = Math.pow(Math.abs(Math.sin(a * 9 + Math.sin(b * 4)) * Math.sin(b * 11 + Math.sin(a * 5))), 10) * 1.6;
            case 2 -> v = Math.max(Math.pow(Math.abs(Math.cos(a * 8)), 30), Math.pow(Math.abs(Math.cos(b * 8)), 30));
            case 3 -> {
                double cloud = Math.sin(a * 2 + Math.sin(b * 3) * 2) + Math.sin(b * 2 + Math.sin(a * 4));
                double star = Math.pow(Math.abs(Math.sin(a * 17) * Math.sin(b * 19)), 40) * 2;
                v = Math.max(0, cloud * 0.35) + star;
                hue += (float) (cloud * 0.08);
                saturation = 0.75f;
            }
            case 4 -> {
                v = Math.pow(1 - Math.abs(Math.sin(a * 2 + Math.sin(b * 5) + 0.6 * Math.sin(b * 13 + a * 3))), 14) * 1.5;
                saturation = 0.35f;
            }
            case 5 -> {
                v = Math.pow(Math.abs(Math.sin(a * 4 + 2 * Math.sin(b * 2)) * Math.sin(b * 3 + Math.sin(a * 6))), 2);
                hue = 0.02f + (float) v * 0.11f;
                saturation = 0.9f;
            }
            case 6 -> {
                v = 0.35 + 0.65 * Math.pow(Math.abs(Math.sin(a * 3 + b * 3)), 3);
                hue = (float) ((a + b) / (Math.PI * 2));
                saturation = 0.8f;
            }
            case 7 -> v = Math.pow(Math.max(Math.abs(Math.sin(a * 5 + b * 3)) * Math.abs(Math.sin(a * 2 - b * 6)), 0), 3)
                    + Math.pow(Math.abs(Math.sin((a + b) * 4)), 40);
            default -> {
                double hex = Math.cos(a * 10) + Math.cos(a * 5 + b * 9) + Math.cos(a * 5 - b * 9);
                v = Math.pow(Math.max(0, 1 - Math.abs(hex + 0.9)), 3);
            }
        }
        float brightness = (float) Math.max(0, Math.min(1, v * strength));
        return java.awt.Color.HSBtoRGB(hue - (float) Math.floor(hue), saturation, brightness) | 0xFF000000;
    }

    private static void hurtColor(MinecraftClient client) {
        Config.use("hitColor");
        int color = Config.flag("hitColor")
                ? ((int) ((1f - Features.value("hitColor", 0) * 0.8f) * 255) << 24) | (Config.accent() & 0xFFFFFF)
                : 0xB2FF0000;
        Config.use(null);
        if (hitColor == 0) hitColor = 0xB2FF0000;
        if (color == hitColor) return;
        hitColor = color;
        var texture = ((com.astrix.mixin.OverlayAccessor) client.gameRenderer.getOverlayTexture()).astrix$texture();
        NativeImage image = texture.getImage();
        if (image == null) return;
        for (int y = 0; y < 8; y++) {
            for (int x = 0; x < 16; x++) image.setColorArgb(x, y, color);
        }
        texture.upload();
    }
}
