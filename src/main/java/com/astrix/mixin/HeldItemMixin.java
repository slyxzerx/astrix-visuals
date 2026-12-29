package com.astrix.mixin;

import com.astrix.Config;
import com.astrix.Features;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Arm;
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
        Arm arm = hand == Hand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
        float side = arm == Arm.RIGHT ? 1f : -1f;
        if (Config.flag("hand") && !item.isEmpty()) {
            float[] o = com.astrix.HandFx.offsets(hand == Hand.OFF_HAND);
            matrices.translate(side * (o[0] - 0.5f) * 2f, (o[1] - 0.5f) * 2f, (0.5f - o[2]) * 1.2f);
            float scale = 0.5f + o[3];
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

    /** The vanilla swing, with its two waves scaled by the chosen strength. */
    @Inject(method = "applySwingOffset", at = @At("HEAD"), cancellable = true, require = 0)
    private void astrix$swing(MatrixStack matrices, Arm arm, float progress, CallbackInfo ci) {
        if (!Config.flag("hand")) return;
        float power = Config.num("handPower", 0.5f) * 2f;
        int side = arm == Arm.RIGHT ? 1 : -1;
        float first = (float) Math.sin(progress * progress * Math.PI) * power;
        float second = (float) Math.sin(Math.sqrt(progress) * Math.PI) * power;
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * (45f - first * 20f)));
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * second * -20f));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(second * -80f));
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * -45f));
        ci.cancel();
    }
}
