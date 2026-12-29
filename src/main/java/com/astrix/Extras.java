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
    private static String glint = "";
    private static int hitColor;

    public static void tick(MinecraftClient client) {
        var o = client.options;
        zero("noShake", o.getDamageTiltStrength());
        zero("noNausea", o.getDistortionEffectScale());
        zero("noSpeed", o.getFovEffectScale());
        zero("noDarkness", o.getDarknessEffectScale());
        swap("noShake", "bob", o.getBobView(), false);
        swap("optimize", "shadows", o.getEntityShadows(), false);
        swap("optimize", "clouds", o.getCloudRenderMode());

        ClientWorld world = client.world;
        if (world != null) {
            if (Config.flag("time")) world.getLevelProperties().setTimeOfDay((long) (Features.value("time", 0) * 23999));
            // Own weather particles replace the server's rain while switched on
            if (Config.flag("weather")) world.setRainGradient(0f);
        }
        enchant(client);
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

    private static void enchant(MinecraftClient client) {
        String wanted = Config.flag("enchant")
                ? Features.style("enchant") + ":" + Config.hue + ":" + Features.value("enchant", 0) : "";
        if (wanted.equals(glint)) return;
        glint = wanted;
        for (String name : new String[]{"item", "entity"}) {
            Identifier id = Identifier.ofVanilla("textures/misc/enchanted_glint_" + name + ".png");
            if (wanted.isEmpty()) {
                client.getTextureManager().destroyTexture(id);
                continue;
            }
            NativeImage image = new NativeImage(128, 128, true);
            int rgb = Config.accent() & 0xFFFFFF;
            float strength = Features.value("enchant", 0);
            int style = Features.style("enchant");
            for (int y = 0; y < 128; y++) {
                for (int x = 0; x < 128; x++) {
                    double a = x * Math.PI * 2 / 128, b = y * Math.PI * 2 / 128;
                    double v = style == 0 ? Math.pow(Math.abs(Math.sin(a * 2 + b * 3 + Math.sin(a * 3) * 2)), 3)
                            : style == 1 ? Math.pow(Math.abs(Math.sin(a * 5) * Math.sin(b * 7 + a * 2)), 6)
                            : (x % 16 < 2 || y % 16 < 2 ? 1 : 0.05);
                    int r = (int) ((rgb >> 16 & 255) * v * strength);
                    int g = (int) ((rgb >> 8 & 255) * v * strength);
                    int bl = (int) ((rgb & 255) * v * strength);
                    image.setColorArgb(x, y, 0xFF000000 | r << 16 | g << 8 | bl);
                }
            }
            client.getTextureManager().registerTexture(id, new NativeImageBackedTexture(image));
        }
    }

    private static void hurtColor(MinecraftClient client) {
        int color = Config.flag("hitColor")
                ? ((int) ((1f - Features.value("hitColor", 0) * 0.8f) * 255) << 24) | (Config.accent() & 0xFFFFFF)
                : 0xB2FF0000;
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
