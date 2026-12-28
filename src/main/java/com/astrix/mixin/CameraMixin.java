package com.astrix.mixin;

import com.astrix.Anim;
import net.minecraft.client.render.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Camera.class)
public class CameraMixin {
    @Inject(method = "clipToSpace", at = @At("RETURN"), cancellable = true, require = 0)
    private void astrix$smooth(CallbackInfoReturnable<Float> cir) {
        cir.setReturnValue(cir.getReturnValueF() * Anim.camera());
    }
}
