package com.astrix.mixin;

import com.astrix.Anim;
import com.astrix.Config;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.PlayerListHud;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardObjective;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerListHud.class)
public class PlayerListMixin {
    @Unique
    private long astrix$opened, astrix$seen;

    @Inject(method = "render", at = @At("HEAD"))
    private void astrix$push(DrawContext context, int width, Scoreboard scoreboard, ScoreboardObjective objective, CallbackInfo ci) {
        long now = net.minecraft.util.Util.getMeasuringTimeMs();
        if (now - astrix$seen > 100) astrix$opened = now;
        astrix$seen = now;
        context.getMatrices().push();
        if (Config.flag("animTab")) context.getMatrices().translate(0f, (Anim.ease(astrix$opened, 250) - 1f) * 80f, 0f);
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void astrix$pop(DrawContext context, int width, Scoreboard scoreboard, ScoreboardObjective objective, CallbackInfo ci) {
        context.getMatrices().pop();
    }
}
