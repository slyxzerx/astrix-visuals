package com.astrix.mixin;

import com.astrix.Combat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.hit.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MinecraftClient.class)
public class MinecraftClientMixin {
    /** A swing that does not land on an entity is a miss and resets the hit counter. */
    @Inject(method = "doAttack", at = @At("HEAD"), require = 0)
    private void astrix$miss(CallbackInfoReturnable<Boolean> cir) {
        HitResult target = ((MinecraftClient) (Object) this).crosshairTarget;
        if (target == null || target.getType() != HitResult.Type.ENTITY) Combat.combo = 0;
    }
}
