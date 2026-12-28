package com.astrix.mixin;

import com.astrix.Config;
import net.minecraft.client.gui.hud.BossBarHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BossBarHud.class)
public class BossBarMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true, require = 0)
    private void astrix$hide(CallbackInfo ci) {
        if (Config.flag("noBossBar")) ci.cancel();
    }
}
