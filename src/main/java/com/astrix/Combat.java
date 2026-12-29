package com.astrix;

import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.Vec3d;

/** Remembers your own hits for the HUD, sounds and effects. */
public final class Combat {
    public static Entity target;
    public static long hitTime;
    public static Vec3d hitAt;
    public static int hits, combo;
    public static float range;
    /** Everything you hit lately, so kill effects know which deaths are yours. */
    public static final java.util.Map<Entity, Long> struck = new java.util.WeakHashMap<>();

    public static void register() {
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (world.isClient && entity instanceof LivingEntity && !player.isSpectator()) {
                long now = System.currentTimeMillis();
                combo = now - hitTime < 3000 ? combo + 1 : 1;
                hits++;
                hitTime = now;
                target = entity;
                struck.put(entity, now);
                range = (float) Math.sqrt(entity.getBoundingBox().squaredMagnitude(player.getEyePos()));
                hitAt = entity.getPos().add(0, entity.getHeight() * 0.6, 0);
                sound();
            }
            return ActionResult.PASS;
        });
    }

    public static void tick(MinecraftClient client) {
        if (client.player != null && client.player.hurtTime > 0) combo = 0;
        if (System.currentTimeMillis() - hitTime > 3000) combo = 0;
    }

    private static void sound() {
        if (!Config.flag("hitSound")) return;
        var manager = MinecraftClient.getInstance().getSoundManager();
        float pitch = 0.5f + Features.value("hitSound", 0) * 1.5f;
        switch (Features.style("hitSound")) {
            case 1 -> manager.play(PositionedSoundInstance.master(SoundEvents.BLOCK_NOTE_BLOCK_BELL, pitch));
            case 2 -> manager.play(PositionedSoundInstance.master(SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, pitch));
            case 3 -> manager.play(PositionedSoundInstance.master(SoundEvents.ENTITY_ARROW_HIT_PLAYER, pitch));
            case 4 -> manager.play(PositionedSoundInstance.master(SoundEvents.BLOCK_NOTE_BLOCK_XYLOPHONE, pitch));
            default -> manager.play(PositionedSoundInstance.master(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, pitch));
        }
    }
}
