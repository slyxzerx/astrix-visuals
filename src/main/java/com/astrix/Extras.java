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
            NativeImage image = new NativeImage(512, 512, true);
            float strength = 0.25f + Features.value("enchant", 0);
            int style = Features.style("enchant");
            for (int y = 0; y < 512; y++) {
                for (int x = 0; x < 512; x++) {
                    image.setColorArgb(x, y, pixel(style, x * Math.PI * 2 / 512, y * Math.PI * 2 / 512, strength));
                }
            }
            NativeImageBackedTexture texture = new NativeImageBackedTexture(image);
            client.getTextureManager().registerTexture(id, texture);
            texture.setFilter(true, false);
        }
    }

    /** One pixel of the glint; every pattern repeats seamlessly (a and b run over a full turn). */
    private static int pixel(int style, double a, double b, float strength) {
        double v;
        float hue = Config.hue;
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
