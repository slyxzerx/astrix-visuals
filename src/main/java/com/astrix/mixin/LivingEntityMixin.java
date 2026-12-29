package com.astrix.mixin;

import com.astrix.Config;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public class LivingEntityMixin {
    @Inject(method = "getHandSwingDuration", at = @At("RETURN"), cancellable = true, require = 0)
    private void astrix$speed(CallbackInfoReturnable<Integer> cir) {
        if ((Object) this != MinecraftClient.getInstance().player || !Config.flag("hand")) return;
        double speed = Math.pow(2, (Config.num("handSpeed", 0.5f) - 0.5f) * 2);
        cir.setReturnValue(Math.max(2, (int) Math.round(cir.getReturnValueI() / speed)));
    }
}
