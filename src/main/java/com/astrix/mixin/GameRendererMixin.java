package com.astrix.mixin;

import com.astrix.AstrixClient;
import com.astrix.Config;
import com.astrix.Features;
import net.minecraft.client.render.GameRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public class GameRendererMixin {
    @Unique
    private float astrix$zoom = 1f;
    @Unique
    private long astrix$last;

    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true, require = 0)
    private void astrix$zoom(CallbackInfoReturnable<Float> cir) {
        boolean held = Config.flag("zoom") && AstrixClient.zoomHeld();
        float target = held ? 1f - 0.85f * Features.value("zoom", 0) : 1f;
        long now = System.nanoTime();
        astrix$zoom += (target - astrix$zoom) * (1f - (float) Math.exp(-(now - astrix$last) / 6.0e7));
        astrix$last = now;
        cir.setReturnValue(cir.getReturnValueF() * astrix$zoom);
    }

    @Inject(method = "getBasicProjectionMatrix", at = @At("RETURN"), cancellable = true, require = 0)
    private void astrix$aspect(CallbackInfoReturnable<Matrix4f> cir) {
        if (!Config.flag("aspect")) return;
        float stretch = 0.6f + Features.value("aspect", 0) * 0.8f;
        cir.setReturnValue(new Matrix4f().scaling(stretch, 1f, 1f).mul(cir.getReturnValue()));
    }

    @Inject(method = "renderHand", at = @At("HEAD"), require = 0)
    private void astrix$handStart(CallbackInfo ci) {
        com.astrix.HandFx.before();
    }

    @Inject(method = "renderHand", at = @At("RETURN"), require = 0)
    private void astrix$handEnd(CallbackInfo ci) {
        com.astrix.HandFx.after();
    }
}
