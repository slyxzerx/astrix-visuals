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
        glintSpeed(o.getGlintSpeed());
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

    private static void glintSpeed(SimpleOption<Double> option) {
        if (Config.flag("enchant")) {
            if (Config.num("glintSpeedWas", -1) < 0) {
                Config.set("glintSpeedWas", option.getValue().floatValue());
                Config.save();
            }
            double wanted = 0.05 + Features.value("enchant", 1) * 0.95;
            if (Math.abs(option.getValue() - wanted) > 0.001) option.setValue(wanted);
        } else if (Config.num("glintSpeedWas", -1) >= 0) {
            option.setValue((double) Config.num("glintSpeedWas", 0.5f));
            Config.set("glintSpeedWas", -1);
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

    private static final NativeImageBackedTexture[] glints = new NativeImageBackedTexture[2];
    private static String glintKey = "";
    private static long glintTime;

    /**
     * Paints both glint textures once, at high resolution, whenever a setting changes;
     * the game itself scrolls them, so there is nothing to redraw each frame.
     */
    static void enchant(MinecraftClient client) {
        String[] names = {"item", "entity"};
        if (!Config.flag("enchant")) {
            if (glints[0] == null) return;
            for (int i = 0; i < 2; i++) {
                client.getTextureManager().destroyTexture(Identifier.ofVanilla("textures/misc/enchanted_glint_" + names[i] + ".png"));
                glints[i] = null;
            }
            glintKey = "";
            return;
        }
        int style = Features.style("enchant") % 3;
        int color = Config.colorOf("enchant");
        float strength = 0.4f + Features.value("enchant", 0) * 0.6f;
        String key = style + " " + color + " " + strength;
        long now = System.currentTimeMillis();
        if (key.equals(glintKey) || now - glintTime < 250) return;
        glintKey = key;
        glintTime = now;
        for (int layer = 0; layer < 2; layer++) {
            // Armour magnifies only a small window of its texture, so it gets more pixels and more lines
            int size = layer == 0 ? 512 : 1024;
            int periods = layer == 0 ? 8 : 24;
            boolean fresh = glints[layer] == null;
            if (fresh) glints[layer] = new NativeImageBackedTexture(new NativeImage(size, size, false));
            NativeImage image = glints[layer].getImage();
            for (int y = 0; y < size; y++) {
                for (int x = 0; x < size; x++) {
                    double a = x * Math.PI * 2 / size, b = y * Math.PI * 2 / size;
                    double phase = switch (style) {
                        case 0 -> b * periods;
                        case 1 -> a * periods;
                        default -> b * periods + 1.6 * Math.sin(a * periods / 2) + 0.6 * Math.sin(a * periods + b * periods / 2);
                    };
                    double v = Math.pow(0.5 + 0.5 * Math.cos(phase), 2.5);
                    double k = strength * (0.28 + 0.72 * v), white = Math.pow(v, 6) * 0.35;
                    int r = channel(color >> 16 & 255, k, white), g = channel(color >> 8 & 255, k, white),
                            bl = channel(color & 255, k, white);
                    image.setColorArgb(x, y, 0xFF000000 | r << 16 | g << 8 | bl);
                }
            }
            if (fresh) {
                client.getTextureManager().registerTexture(Identifier.ofVanilla("textures/misc/enchanted_glint_" + names[layer] + ".png"), glints[layer]);
            }
            glints[layer].setFilter(true, false);
            glints[layer].upload();
        }
    }

    private static int channel(int base, double k, double white) {
        return (int) Math.min(255, base * k + 255 * white * k);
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
