package com.astrix.mixin;

import com.astrix.Anim;
import com.astrix.FreeLook;
import net.minecraft.client.render.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Camera.class)
public class CameraMixin {
    @Inject(method = "clipToSpace", at = @At("RETURN"), cancellable = true, require = 0)
    private void astrix$smooth(CallbackInfoReturnable<Float> cir) {
        cir.setReturnValue(cir.getReturnValueF() * Anim.camera());
    }

    @ModifyArgs(method = "update", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/Camera;setRotation(FF)V", ordinal = 0))
    private void astrix$freeLook(Args args) {
        if (FreeLook.active) {
            args.set(0, FreeLook.yaw);
            args.set(1, FreeLook.pitch);
        }
    }
}
