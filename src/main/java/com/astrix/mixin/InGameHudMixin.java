package com.astrix.mixin;

import com.astrix.Config;
import com.astrix.Crosshair;
import com.astrix.MotionBlur;
import com.astrix.Hotbar;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InGameHud.class)
public class InGameHudMixin {
    @Inject(method = "renderHotbar", at = @At("HEAD"), cancellable = true)
    private void astrix$hotbar(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        if (Config.hud && Config.on[Config.HOTBAR] && Hotbar.render(context)) ci.cancel();
    }

    @Inject(method = "renderVignetteOverlay", at = @At("HEAD"), cancellable = true, require = 0)
    private void astrix$vignette(CallbackInfo ci) {
        if (Config.flag("noVignette")) ci.cancel();
    }

    @Inject(method = "renderOverlay", at = @At("HEAD"), cancellable = true, require = 0)
    private void astrix$freeze(DrawContext context, Identifier texture, float opacity, CallbackInfo ci) {
        if (Config.flag("noFreeze") && texture.getPath().contains("powder_snow")) ci.cancel();
    }

    @Inject(method = "renderScoreboardSidebar(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/render/RenderTickCounter;)V",
            at = @At("HEAD"), cancellable = true, require = 0)
    private void astrix$scoreboard(CallbackInfo ci) {
        if (Config.flag("noScoreboard")) ci.cancel();
    }

    @Inject(method = "render", at = @At("HEAD"), require = 0)
    private void astrix$blur(CallbackInfo ci) {
        MotionBlur.apply();
    }

    @Inject(method = "renderCrosshair", at = @At("HEAD"), cancellable = true, require = 0)
    private void astrix$crosshair(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        if (Config.flag("crosshair") && Crosshair.render(context)) ci.cancel();
    }
}
