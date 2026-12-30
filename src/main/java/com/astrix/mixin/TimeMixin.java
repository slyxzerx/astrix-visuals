package com.astrix.mixin;

import com.astrix.Config;
import com.astrix.Features;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.s2c.play.WorldTimeUpdateS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPlayNetworkHandler.class)
public class TimeMixin {
    /** The server keeps sending its own time; put the chosen one back at once so the sky does not blink. */
    @Inject(method = "onWorldTimeUpdate", at = @At("TAIL"))
    private void astrix$keepTime(WorldTimeUpdateS2CPacket packet, CallbackInfo ci) {
        var world = MinecraftClient.getInstance().world;
        if (world != null && Config.flag("time")) {
            world.getLevelProperties().setTimeOfDay((long) (Features.value("time", 0) * 23999));
        }
    }
}
