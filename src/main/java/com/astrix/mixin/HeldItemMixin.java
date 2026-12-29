package com.astrix.mixin;

import com.astrix.Config;
import com.astrix.Features;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import net.minecraft.util.math.RotationAxis;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HeldItemRenderer.class)
public class HeldItemMixin {
    @Inject(method = "renderFirstPersonItem", at = @At("HEAD"))
    private void astrix$move(AbstractClientPlayerEntity player, float tickDelta, float pitch, Hand hand, float swing,
                             ItemStack item, float equip, MatrixStack matrices, VertexConsumerProvider consumers, int light,
                             CallbackInfo ci) {
        matrices.push();
        float side = hand == Hand.MAIN_HAND ? 1f : -1f;
        if (Config.flag("hand") && !item.isEmpty()) {
            matrices.translate(side * (Features.value("hand", 0) - 0.5f), Features.value("hand", 1) - 0.5f,
                    (0.5f - Features.value("hand", 2)) * 1.2f);
            float scale = 0.5f + Features.value("hand", 3);
            matrices.translate(side * 0.56f, -0.52f, -0.72f);
            matrices.scale(scale, scale, scale);
            matrices.translate(side * -0.56f, 0.52f, 0.72f);
        }
        if (Config.flag("handAnim") && swing > 0) {
            float wave = (float) Math.sin(swing * Math.PI);
            float power = 0.3f + Features.value("handAnim", 0) * 1.4f;
            matrices.translate(side * 0.56f, -0.52f, -0.72f);
            switch (Features.style("handAnim")) {
                case 0 -> matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * swing * 360f));
                case 1 -> matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * wave * 70f * power));
                case 2 -> matrices.scale(1 + wave * 0.35f * power, 1 + wave * 0.35f * power, 1 + wave * 0.35f * power);
                default -> matrices.translate(0f, 0f, -wave * 0.4f * power);
            }
            matrices.translate(side * -0.56f, 0.52f, 0.72f);
        }
    }

    @Inject(method = "renderFirstPersonItem", at = @At("RETURN"))
    private void astrix$restore(AbstractClientPlayerEntity player, float tickDelta, float pitch, Hand hand, float swing,
                                ItemStack item, float equip, MatrixStack matrices, VertexConsumerProvider consumers, int light,
                                CallbackInfo ci) {
        matrices.pop();
    }
}
