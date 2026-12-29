package com.astrix.mixin;

import com.astrix.Config;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.BackgroundRenderer;
import net.minecraft.client.render.Fog;
import net.minecraft.entity.effect.StatusEffects;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BackgroundRenderer.class)
public class FogMixin {
    @Inject(method = "applyFog", at = @At("RETURN"), cancellable = true, require = 0)
    private static void astrix$fog(CallbackInfoReturnable<Fog> cir) {
        var player = MinecraftClient.getInstance().player;
        if (!Config.flag("fog") || player == null || player.isSubmergedInWater() || player.isInLava()
                || player.hasStatusEffect(StatusEffects.BLINDNESS) || player.hasStatusEffect(StatusEffects.DARKNESS)) return;
        float end = 24f + com.astrix.Features.value("fog", 0) * 300f;
        Config.use("fog");
        int color = Config.accent();
        Config.use(null);
        cir.setReturnValue(new Fog(end * 0.25f, end, cir.getReturnValue().shape(),
                (color >> 16 & 255) / 255f, (color >> 8 & 255) / 255f, (color & 255) / 255f, 1f));
    }
}
