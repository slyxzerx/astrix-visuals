package com.astrix;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.SimpleOption;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;

/** Full Bright and switches that map to vanilla accessibility options. */
public final class Extras {
    public static void tick(MinecraftClient client) {
        var o = client.options;
        zero("noShake", o.getDamageTiltStrength());
        zero("noNausea", o.getDistortionEffectScale());
        zero("noSpeed", o.getFovEffectScale());
        zero("noDarkness", o.getDarknessEffectScale());
        if (Config.flag("noShake") && o.getBobView().getValue()) {
            o.getBobView().setValue(false);
            Config.set("bobWas", 1);
            Config.save();
        } else if (!Config.flag("noShake") && Config.num("bobWas", 0) == 1) {
            o.getBobView().setValue(true);
            Config.set("bobWas", 0);
            Config.save();
        }

        if (client.player == null) return;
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

    /** Sets an option to zero while the switch is on and puts the old value back afterwards. */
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
}
