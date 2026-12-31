package com.astrix;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.TntEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.entity.effect.StatusEffectInstance;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class Hud {
    /** Last drawn x, y, width, height of each panel on screen; width 0 means hidden. */
    public static final int[][] BOUNDS = new int[Config.COUNT][4];
    public static final String[] BUTTONS = {"«", "II", "»", "−", "+"};
    private static final int[] KEYS = {Spotify.PREVIOUS, Spotify.PLAY, Spotify.NEXT, Spotify.QUIETER, Spotify.LOUDER};

    public static void render(DrawContext c) {
        MinecraftClient mc = MinecraftClient.getInstance();
        ClientPlayerEntity player = mc.player;
        for (int i = 0; i < Config.COUNT; i++) if (i != Config.HOTBAR) BOUNDS[i][2] = 0;
        if (!Config.hud || player == null || mc.options.hudHidden || mc.getDebugHud().shouldShowDebugHud()) return;
        animate();
        boolean editing = mc.currentScreen instanceof ChatScreen;
        extraPanels(c, mc, player, editing);

        if (show(Config.BRAND)) brand(c, mc, player, editing);

        if (show(Config.COORDS)) {
            double dx = player.getX() - player.prevX;
            double dz = player.getZ() - player.prevZ;
            String coords = "X " + player.getBlockX() + "   Y " + player.getBlockY() + "   Z " + player.getBlockZ();
            String speed = String.format(Locale.ROOT, "%.1f блок/с", Math.sqrt(dx * dx + dz * dz) * 20);
            int cw = Draw.width(coords);
            open(c, Config.COORDS, cw + Draw.width(speed) + 28, 20);
            Draw.text(c, coords, 8, 5, Draw.WHITE);
            Draw.text(c, speed, 20 + cw, 5, Config.accent());
            Draw.end(c);
        }

        if (show(Config.KEYS)) {
            open(c, Config.KEYS, 140, 46);
            Draw.text(c, "Горячие клавиши", 8, 6, Config.accent());
            row(c, 19, "HUD", "Y");
            row(c, 31, "Меню", "RSHIFT");
            Draw.end(c);
        }

        if (show(Config.EFFECTS)) {
            List<Row> rows = new ArrayList<>();
            for (StatusEffectInstance effect : player.getStatusEffects()) {
                if (!effect.shouldShowIcon()) continue;
                int seconds = effect.getDuration() / 20;
                String time = effect.isInfinite() ? "∞" : seconds < 60 ? seconds + "s" : seconds / 60 + "m" + seconds % 60 + "s";
                String name = effect.getEffectType().value().getName().getString();
                if (effect.getAmplifier() > 0) name += " " + roman(effect.getAmplifier() + 1);
                int color = 0xFF000000 | effect.getEffectType().value().getColor();
                var sprite = mc.getStatusEffectSpriteManager().getSprite(effect.getEffectType());
                rows.add(new Row(name, time, color, (ctx, y) -> ctx.drawSpriteStretched(RenderLayer::getGuiTextured, sprite, 14, y, 10, 10)));
            }
            if (rows.isEmpty() && editing) {
                rows.add(new Row("Strength I", "3s", 0xFFFFC820, icon(new ItemStack(Items.IRON_SWORD))));
            }
            card(c, Config.EFFECTS, "Potions", false, rows);
        }

        if (show(Config.SPOTIFY) && (Spotify.running || editing)) {
            open(c, Config.SPOTIFY, 190, 68);
            Draw.round(c, 6, 6, 42, 42, 8, 0x33FFFFFF);
            if (Spotify.art.isEmpty()) Draw.text(c, "♪", 24, 22, Config.accent());
            else Images.art(c, Spotify.art, 7, 7, 40, Config.size[Config.SPOTIFY]);
            String song = Spotify.song.isEmpty() ? "Включите музыку" : Spotify.song;
            Draw.text(c, Draw.fit(song, 106), 54, 8, Draw.WHITE);
            for (int i = 0; i < 6; i++) {
                double wave = Math.abs(Math.sin(System.currentTimeMillis() / (110.0 + i * 37) + i));
                float bar = Spotify.playing ? 2 + (float) (wave * 9) : 2;
                Draw.round(c, 164 + i * 3.5f, 17 - bar, 2.5f, bar, 1, Config.accent());
            }
            for (int i = 0; i < BUTTONS.length; i++) {
                String label = i == 1 && !Spotify.playing ? "▶" : BUTTONS[i];
                int bx = 54 + i * 26;
                Draw.round(c, bx, 24, 22, 22, 11, i == 1 ? Config.accent() : 0x2AFFFFFF);
                Draw.text(c, label, bx + (22 - Draw.width(label)) / 2, 30, i == 1 ? 0xFF100C24 : Draw.WHITE);
            }
            float done = Spotify.progress();
            Draw.round(c, 8, 54, 174, 3, 1.5f, 0x33FFFFFF);
            if (done > 0) Draw.round(c, 8, 54, 174 * done, 3, 1.5f, Config.accent());
            Draw.round(c, 8 + 174 * done - 3, 52.5f, 6, 6, 3, Draw.WHITE);
            Draw.text(c, Spotify.clock(done), 8, 58, Draw.MUTED);
            Draw.text(c, Spotify.clock(1f), 182 - Draw.width(Spotify.clock(1f)), 58, Draw.MUTED);
            Draw.end(c);
        }
    }

    private static void extraPanels(DrawContext c, MinecraftClient mc, ClientPlayerEntity player, boolean editing) {
        var inventory = player.getInventory();

        if (show(Config.ARMOR)) {
            boolean vertical = (int) Config.num("armor.style", 0) == 1;
            open(c, Config.ARMOR, vertical ? 28 : 90, vertical ? 96 : 27);
            for (int i = 0; i < 4; i++) {
                ItemStack stack = inventory.armor.get(3 - i);
                if (stack.isEmpty() && editing) {
                    stack = new ItemStack(new net.minecraft.item.Item[]{Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE,
                            Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS}[i]);
                }
                if (stack.isEmpty()) continue;
                int x = vertical ? 6 : 7 + i * 20;
                int y = vertical ? 4 + i * 23 : 4;
                c.drawItem(stack, x, y);
                float left = stack.isDamageable() ? 1f - stack.getDamage() / (float) stack.getMaxDamage() : 1f;
                Draw.round(c, x, y + 18.5f, 16, 1.5f, 0.7f, 0x33FFFFFF);
                Draw.round(c, x, y + 18.5f, 16 * left, 1.5f, 0.7f, java.awt.Color.HSBtoRGB(left * 0.33f, 0.6f, 0.95f) | 0xFF000000);
            }
            Draw.end(c);
        }

        if (show(Config.TARGET)) target(c, mc, player, editing);

        if (show(Config.KEYSTROKES)) {
            var o = mc.options;
            open(c, Config.KEYSTROKES, 70, 82);
            key(c, 25, 4, 20, "W", o.forwardKey.isPressed());
            key(c, 3, 26, 20, "A", o.leftKey.isPressed());
            key(c, 25, 26, 20, "S", o.backKey.isPressed());
            key(c, 47, 26, 20, "D", o.rightKey.isPressed());
            key(c, 3, 48, 31, "ЛКМ", o.attackKey.isPressed());
            key(c, 36, 48, 31, "ПКМ", o.useKey.isPressed());
            Draw.round(c, 3, 70, 64, 8, 3, o.jumpKey.isPressed() ? Config.accent() : 0x2AFFFFFF);
            Draw.end(c);
        }

        if (show(Config.COOLDOWNS)) {
            List<Row> rows = new ArrayList<>();
            List<Object> seen = new ArrayList<>();
            for (int i = 0; i < inventory.size(); i++) {
                ItemStack stack = inventory.getStack(i);
                if (stack.isEmpty() || seen.contains(stack.getItem())) continue;
                seen.add(stack.getItem());
                float left = player.getItemCooldownManager().getCooldownProgress(stack, 0f);
                if (left > 0) rows.add(new Row(stack.getName().getString(), timeLeft(stack.getItem(), left), 0xFF6BE08A, icon(stack)));
                else started.remove(stack.getItem());
            }
            if (rows.isEmpty() && editing) {
                rows.add(new Row("Chorus Fruit", "0:00", 0xFF6BE08A, icon(new ItemStack(Items.CHORUS_FRUIT))));
            }
            card(c, Config.COOLDOWNS, "Cooldowns", true, rows);
        }

        if (show(Config.TNT)) tnt(c, mc, player, editing);

        if (show(Config.SATURATION)) {
            float saturation = player.getHungerManager().getSaturationLevel();
            bar(c, Config.SATURATION, "Saturation", String.format(Locale.ROOT, "%.1f", saturation), saturation / 20f);
        }

        if (show(Config.INVENTORY)) {
            open(c, Config.INVENTORY, 170, 62);
            for (int i = 0; i < 27; i++) {
                int x = 4 + i % 9 * 18;
                int y = 4 + i / 9 * 18;
                Draw.round(c, x, y, 17, 17, 4, 0x14FFFFFF);
                ItemStack stack = inventory.main.get(9 + i);
                if (stack.isEmpty()) continue;
                c.drawItem(stack, x, y);
                c.drawStackOverlay(mc.textRenderer, stack, x, y);
            }
            Draw.end(c);
        }

        if (show(Config.TOTEMS)) {
            int totems = 0;
            for (int i = 0; i < inventory.size(); i++) {
                if (inventory.getStack(i).isOf(Items.TOTEM_OF_UNDYING)) totems += inventory.getStack(i).getCount();
            }
            open(c, Config.TOTEMS, 44, 24);
            c.drawItem(new ItemStack(Items.TOTEM_OF_UNDYING), 4, 4);
            Draw.text(c, "x" + totems, 24, 8, totems == 0 ? 0xFFFF6B6B : Draw.WHITE);
            Draw.end(c);
        }

        if (show(Config.FALL)) {
            int damage = player.fallDistance > 3 ? (int) Math.ceil(player.fallDistance - 3) : 0;
            if (damage > 0 || editing) bar(c, Config.FALL, "Fall Damage", damage + " HP", damage / 20f);
        }

        if (show(Config.HITS)) {
            String range = Combat.hits == 0 ? "—" : String.format(Locale.ROOT, "%.2f м", Combat.range);
            list(c, Config.HITS, "Hit Stats", new ArrayList<>(List.of(new String[]{"Всего", String.valueOf(Combat.hits)},
                    new String[]{"Дистанция", range})), editing);
        }

        if (show(Config.PROGRESS) && (player.isUsingItem() || editing)) {
            int total = player.isUsingItem() ? player.getActiveItem().getMaxUseTime(player) : 1;
            float done = player.isUsingItem() && total < 1200 ? 1f - player.getItemUseTimeLeft() / (float) total : 0.6f;
            bar(c, Config.PROGRESS, "Use", Math.round(done * 100) + "%", done);
        }

        if (show(Config.COMBO) && (Combat.combo > 0 || editing)) {
            open(c, Config.COMBO, 40, 20, true);
            String value = "x" + Math.max(Combat.combo, 1);
            Draw.text(c, value, 20 - Draw.width(value) / 2, 3, Draw.WHITE);
            float left = Math.max(0, 1f - (System.currentTimeMillis() - Combat.hitTime) / 3000f);
            Draw.round(c, 10, 15, 20, 2.5f, 1.2f, 0x44FFFFFF);
            if (left > 0) Draw.round(c, 10, 15, 20 * left, 2.5f, 1.2f, Config.accent());
            Draw.end(c);
        }

        float threshold = 4f + Features.value("lowHp", 0) * 10f;
        if (Config.flag("lowHp") && player.getHealth() <= threshold) {
            float strength = 0.3f + Features.value("lowHp", 1) * 0.7f;
            if (Features.style("lowHp") == 1) strength *= 0.55f + 0.45f * (float) Math.sin(System.currentTimeMillis() / 180.0);
            int w = c.getScaledWindowWidth();
            int h = c.getScaledWindowHeight();
            int rgb = Config.colorOf("lowHp") & 0xFFFFFF;
            for (int i = 0; i < 24; i++) {
                int color = ((int) (strength * 90 * (1 - i / 24f)) << 24) | rgb;
                c.fill(i * 2, 0, i * 2 + 2, h, color);
                c.fill(w - i * 2 - 2, 0, w - i * 2, h, color);
                c.fill(48, i * 2, w - 48, i * 2 + 2, color);
                c.fill(48, h - i * 2 - 2, w - 48, h - i * 2, color);
            }
        }
    }

    // ---- watermark that turns into a music bar ----

    private static float morph, expand, shownWidth;
    private static long brandFrame, lastPlaying;
    private static final int[] MUSIC = new int[4];

    private static float ease(float from, float to, float passed, float speed) {
        float next = from + (to - from) * (1f - (float) Math.exp(-passed / speed));
        return Math.abs(to - next) < 0.005f ? to : next;
    }

    private static int faded(int color, float alpha) {
        return ((int) ((color >>> 24) * Math.max(0, Math.min(1, alpha))) << 24) | (color & 0xFFFFFF);
    }

    private static boolean over(MinecraftClient mc, int[] b) {
        var window = mc.getWindow();
        double x = mc.mouse.getX() * window.getScaledWidth() / Math.max(1, window.getWidth());
        double y = mc.mouse.getY() * window.getScaledHeight() / Math.max(1, window.getHeight());
        return b[2] > 0 && x >= b[0] && x < b[0] + b[2] && y >= b[1] && y < b[1] + b[3];
    }

    private static void brand(DrawContext c, MinecraftClient mc, ClientPlayerEntity player, boolean editing) {
        long now = System.currentTimeMillis();
        float passed = Math.min(100, now - brandFrame);
        brandFrame = now;
        if (Spotify.playing) lastPlaying = now;
        boolean hover = editing && morph > 0.5f && over(mc, MUSIC);
        boolean music = !Config.on[Config.SPOTIFY] && Spotify.running && !Spotify.song.isEmpty()
                && (now - lastPlaying < 5000 || hover);
        morph = ease(morph, music ? 1f : 0f, passed, 110f);
        expand = ease(expand, music && hover ? 1f : 0f, passed, 90f);

        PlayerListEntry entry = mc.getNetworkHandler() == null ? null
                : mc.getNetworkHandler().getPlayerListEntry(player.getUuid());
        int ping = entry == null ? 0 : entry.getLatency();
        String info = player.getName().getString() + "   " + mc.getCurrentFps() + " fps   " + ping + " ms";
        int brand = Draw.width("Astrix");
        float plain = 28 + brand + 14 + Draw.width(info) + 10;
        String song = Draw.fit(Spotify.song, 110);
        float compact = 28 + Draw.width(song) + 34;
        float target = plain + (compact - plain) * morph;
        target += Math.max(0, 150 - compact) * expand;
        shownWidth = shownWidth == 0 ? target : ease(shownWidth, target, passed, 60f);
        int w = Math.round(shownWidth);
        int h = 22 + Math.round(42 * expand);

        open(c, Config.BRAND, w, h);
        System.arraycopy(BOUNDS[Config.BRAND], 0, MUSIC, 0, 4);
        if (morph < 0.5f) {
            float a = 1f - morph * 2f;
            Images.logo(c, 7, 2, 18, Config.size[Config.BRAND]);
            if (a > 0.05f) {
                Draw.text(c, "Astrix", 28, 6, faded(Config.accent(), a));
                Draw.text(c, info, 28 + brand + 14, 6, faded(Draw.WHITE, a));
            }
        } else {
            float a = morph * 2f - 1f;
            if (Spotify.art.isEmpty()) Draw.text(c, "♪", 12, 6, Config.accent());
            else Images.art(c, Spotify.art, 6, 3, 16, Config.size[Config.BRAND]);
            if (a > 0.05f) Draw.text(c, song, 28, 6, faded(Draw.WHITE, a));
            for (int i = 0; i < 5; i++) {
                double wave = Math.abs(Math.sin(now / (110.0 + i * 37) + i));
                float bar = Spotify.playing ? 2 + (float) (wave * 9) : 2;
                Draw.round(c, w - 25 + i * 3.5f, 11 - bar / 2, 2.5f, bar, 1, Config.accent());
            }
            if (expand > 0.85f) {
                String[] labels = {"«", "−10", Spotify.playing ? "II" : "▶", "+10", "»"};
                int start = (w - 128) / 2;
                for (int i = 0; i < 5; i++) {
                    int bx = start + i * 26;
                    Draw.round(c, bx, 24, 24, 17, 8, i == 2 ? Config.accent() : 0x2AFFFFFF);
                    Draw.text(c, labels[i], bx + 12 - Draw.width(labels[i]) / 2, 28, i == 2 ? 0xFF100C24 : Draw.WHITE);
                }
                float done = Spotify.progress();
                Draw.round(c, 8, 46, w - 16, 3, 1.5f, 0x33FFFFFF);
                if (done > 0) Draw.round(c, 8, 46, (w - 16) * done, 3, 1.5f, Config.accent());
                Draw.text(c, Spotify.clock(done), 8, 52, Draw.MUTED);
                Draw.text(c, Spotify.clock(1f), w - 8 - Draw.width(Spotify.clock(1f)), 52, Draw.MUTED);
            }
        }
        Draw.end(c);
    }

    /** Buttons and progress bar of the opened music bar. */
    public static boolean clickMusic(double mouseX, double mouseY) {
        int[] b = BOUNDS[Config.BRAND];
        if (b[2] == 0 || expand < 0.85f) return false;
        double x = (mouseX - b[0]) / Config.size[Config.BRAND];
        double y = (mouseY - b[1]) / Config.size[Config.BRAND];
        double w = b[2] / Config.size[Config.BRAND];
        if (x >= 8 && x <= w - 8 && y >= 43 && y < 52) {
            Spotify.seek((float) ((x - 8) / (w - 16)));
            return true;
        }
        double start = (w - 128) / 2;
        for (int i = 0; i < 5; i++) {
            if (x < start + i * 26 || x >= start + i * 26 + 24 || y < 24 || y >= 41) continue;
            if (i == 0) Spotify.press(Spotify.PREVIOUS);
            else if (i == 1) Spotify.skip(-10);
            else if (i == 2) Spotify.press(Spotify.PLAY);
            else if (i == 3) Spotify.skip(10);
            else Spotify.press(Spotify.NEXT);
            return true;
        }
        return false;
    }

    // ---- Target HUD ----

    private static LivingEntity shownTarget;
    private static float shownHp, trailHp;
    private static long targetFrame;

    private static void target(DrawContext c, MinecraftClient mc, ClientPlayerEntity player, boolean editing) {
        Entity looked = mc.targetedEntity;
        if (looked == null && System.currentTimeMillis() - Combat.hitTime < 3000) looked = Combat.target;
        LivingEntity target = looked instanceof LivingEntity living && living.isAlive() && !living.isInvisible()
                && player.canSee(living) ? living : editing ? player : null;
        long now = System.currentTimeMillis();
        float passed = Math.min(100, now - targetFrame);
        targetFrame = now;
        if (target == null) return;
        float health = target.getHealth() + target.getAbsorptionAmount();
        if (target != shownTarget) {
            shownTarget = target;
            shownHp = trailHp = health;
        }
        shownHp = ease(shownHp, health, passed, 130f);
        trailHp = Math.max(shownHp, ease(trailHp, health, passed, 420f));
        float max = Math.max(1f, target.getMaxHealth());

        int id = Config.TARGET;
        open(c, id, 134, 40);
        int back = Config.background(Config.opacity[id]);
        boolean neon = (int) Config.num("targethud.style", 0) == 1;
        int glow = Config.accent() & 0xFFFFFF;
        if (neon) {
            for (int i = 4; i >= 1; i--) Draw.round(c, -i, -i, 134 + i * 2, 40 + i * 2, 8 + i, (60 - i * 11) << 24 | glow);
            Draw.round(c, -0.7f, -0.7f, 135.4f, 41.4f, 8.7f, 0xFF000000 | glow);
            Draw.round(c, 0, 0, 134, 40, 8, 0xF5000000 | (back & 0xFFFFFF));
        }
        if (target instanceof AbstractClientPlayerEntity other) {
            PlayerSkinDrawer.draw(c, other.getSkinTextures(), 8, 7, 20);
        } else {
            c.getMatrices().push();
            c.getMatrices().translate(8f, 7f, 0f);
            c.getMatrices().scale(20 / 24f, 20 / 24f, 1f);
            if (!face(c, target, 0, 0)) Images.logo(c, 0, 0, 24, Config.size[id]);
            c.getMatrices().pop();
        }
        String hp = Math.round(shownHp) + "hp";
        Draw.text(c, Draw.fit(target.getName().getString(), 96 - Draw.width(hp)), 33, 12, Draw.WHITE);
        Draw.text(c, hp, 126 - Draw.width(hp), 12, Config.accent());
        Draw.round(c, 8, 30, 118, 4.5f, 2.2f, 0x33FFFFFF);
        Draw.round(c, 8, 30, 118 * Math.min(1f, trailHp / max), 4.5f, 2.2f, 0x88FFFFFF);
        Draw.round(c, 8, 30, 118 * Math.min(1f, shownHp / max), 4.5f, 2.2f, Config.accent());

        // Below: the held item in its own square, then what is worn
        List<ItemStack> gear = new ArrayList<>();
        for (var slot : new net.minecraft.entity.EquipmentSlot[]{net.minecraft.entity.EquipmentSlot.MAINHAND,
                net.minecraft.entity.EquipmentSlot.OFFHAND, net.minecraft.entity.EquipmentSlot.HEAD,
                net.minecraft.entity.EquipmentSlot.CHEST, net.minecraft.entity.EquipmentSlot.LEGS,
                net.minecraft.entity.EquipmentSlot.FEET}) {
            ItemStack stack = target.getEquippedStack(slot);
            if (!stack.isEmpty()) gear.add(stack);
        }
        if (gear.isEmpty() && editing) gear.add(new ItemStack(Items.DIAMOND_SWORD));
        float from = 67 - (gear.size() * 23 - 2) / 2f;
        for (int i = 0; i < gear.size(); i++) {
            c.getMatrices().push();
            c.getMatrices().translate(from + i * 23, 44f, 0f);
            Draw.round(c, 0, 0, 21, 21, 5, back);
            c.drawItem(gear.get(i), 2, 2);
            c.getMatrices().pop();
        }

        // The circle: what the target is doing right now
        boolean using = target.isUsingItem();
        if (using || editing) {
            ItemStack used = using ? target.getActiveItem() : new ItemStack(Items.GOLDEN_APPLE);
            int total = using ? used.getMaxUseTime(target) : 32;
            boolean timed = total > 0 && total < 1200;
            float done = !using ? 0.65f : timed ? 1f - target.getItemUseTimeLeft() / (float) total : 1f;
            boolean fits = BOUNDS[id][0] + 172 * Config.size[id] <= c.getScaledWindowWidth();
            int cx = fits ? 154 : -20;
            Draw.round(c, cx - 16, 4, 32, 32, 16, back);
            for (int i = 0; i < 64; i++) {
                double a = -Math.PI / 2 + Math.PI * 2 * i / 64;
                Draw.round(c, cx + (float) Math.cos(a) * 13 - 1.2f, 20 + (float) Math.sin(a) * 13 - 1.2f, 2.4f, 2.4f, 1.2f,
                        i / 64f < done ? Config.accent() : 0x26FFFFFF);
            }
            c.drawItem(used, cx - 8, 12);
            if (using) {
                String left = String.format(Locale.ROOT, "%.1fс", (timed ? target.getItemUseTimeLeft() : target.getItemUseTime()) / 20f);
                Draw.text(c, left, cx - Draw.width(left) / 2, 38, Draw.WHITE);
            }
        }
        Draw.end(c);
    }

    /** The face of a common mob, cut from its own texture. */
    private static boolean face(DrawContext c, LivingEntity e, int x, int y) {
        var type = e.getType();
        String texture;
        int tall = 8, height = 64;
        if (type == net.minecraft.entity.EntityType.VILLAGER) texture = "villager/villager";
        else if (type == net.minecraft.entity.EntityType.WANDERING_TRADER) texture = "wandering_trader";
        else if (type == net.minecraft.entity.EntityType.ZOMBIE) texture = "zombie/zombie";
        else if (type == net.minecraft.entity.EntityType.SKELETON) {
            texture = "skeleton/skeleton";
            height = 32;
        } else if (type == net.minecraft.entity.EntityType.CREEPER) {
            texture = "creeper/creeper";
            height = 32;
        } else return false;
        boolean trader = texture.startsWith("villager") || texture.equals("wandering_trader");
        if (trader) tall = 10;
        var id = net.minecraft.util.Identifier.ofVanilla("textures/entity/" + texture + ".png");
        int wide = trader ? 20 : 24, left = x + (24 - wide) / 2;
        c.drawTexture(RenderLayer::getGuiTextured, id, left, y, 8f, 8f, wide, 24, 8, tall, 64, height, -1);
        // The villager nose is a separate box in front of the face
        if (trader) c.drawTexture(RenderLayer::getGuiTextured, id, left + 8, y + 15, 26f, 2f, 5, 9, 2, 4, 64, height, -1);
        return true;
    }

    /** Small red tags with the time left before each visible TNT explodes. */
    private static void tnt(DrawContext c, MinecraftClient mc, ClientPlayerEntity player, boolean editing) {
        List<String> rows = new ArrayList<>();
        for (Entity e : mc.world.getEntities()) {
            if (e instanceof TntEntity tnt && rows.size() < 4 && player.canSee(tnt)) {
                rows.add(String.format(Locale.ROOT, "%.1fs", tnt.getFuse() / 20f));
            }
        }
        if (rows.isEmpty() && editing) rows.add("1.7s");
        if (rows.isEmpty()) return;
        int w = 40;
        int h = rows.size() * 12 + 2;
        open(c, Config.TNT, w, h);
        Draw.round(c, 0, 0, w, h, 4, ((int) (Config.opacity[Config.TNT] * 170) << 24) | 0xB02020);
        for (int i = 0; i < rows.size(); i++) {
            c.getMatrices().push();
            c.getMatrices().translate(3f, 2f + i * 12, 0f);
            c.getMatrices().scale(0.625f, 0.625f, 1f);
            c.drawItem(new ItemStack(Items.TNT), 0, 0);
            c.getMatrices().pop();
            Draw.text(c, rows.get(i), 36 - Draw.width(rows.get(i)), 3 + i * 12, Draw.WHITE);
        }
        Draw.end(c);
    }

    private static void key(DrawContext c, int x, int y, int w, String label, boolean down) {
        Draw.round(c, x, y, w, 20, 5, down ? Config.accent() : 0x2AFFFFFF);
        Draw.text(c, label, x + (w - Draw.width(label)) / 2, y + 6, down ? 0xFF100C24 : Draw.WHITE);
    }

    private static void list(DrawContext c, int id, String title, List<String[]> rows, boolean editing) {
        if (rows.isEmpty() && editing) rows.add(new String[]{"Пример", "—"});
        if (rows.isEmpty()) return;
        open(c, id, 140, 22 + rows.size() * 12);
        Draw.text(c, title, 8, 6, Config.accent());
        for (int i = 0; i < rows.size(); i++) row(c, 19 + i * 12, rows.get(i)[0], rows.get(i)[1]);
        Draw.end(c);
    }

    private static void bar(DrawContext c, int id, String title, String value, float share) {
        open(c, id, 110, 26);
        Draw.text(c, title, 8, 5, Config.accent());
        Draw.text(c, value, 102 - Draw.width(value), 5, Draw.WHITE);
        Draw.round(c, 8, 18, 94, 3, 1.5f, 0x33FFFFFF);
        if (share > 0) Draw.round(c, 8, 18, 94 * Math.min(1f, share), 3, 1.5f, Config.accent());
        Draw.end(c);
    }

    /** Returns true if the click landed on a Spotify button or the progress bar. */
    public static boolean clickSpotify(double mouseX, double mouseY) {
        int[] b = BOUNDS[Config.SPOTIFY];
        if (b[2] == 0) return false;
        double x = (mouseX - b[0]) / Config.size[Config.SPOTIFY];
        double y = (mouseY - b[1]) / Config.size[Config.SPOTIFY];
        if (x >= 8 && x <= 182 && y >= 50 && y < 60) {
            Spotify.seek((float) ((x - 8) / 174));
            return true;
        }
        for (int i = 0; i < BUTTONS.length; i++) {
            if (x >= 54 + i * 26 && x < 76 + i * 26 && y >= 24 && y < 46) {
                Spotify.press(KEYS[i]);
                return true;
            }
        }
        return false;
    }

    private static final float[] appear = new float[Config.COUNT];
    private static long appearFrame;

    private static void animate() {
        long now = System.currentTimeMillis();
        float passed = Math.min(100, now - appearFrame);
        appearFrame = now;
        for (int i = 0; i < Config.COUNT; i++) appear[i] = ease(appear[i], Config.on[i] ? 1f : 0f, passed, 90f);
    }

    /** A panel stays on screen while it fades out. */
    private static boolean show(int id) {
        return appear[id] > 0.02f;
    }

    private interface Icon {
        void draw(DrawContext c, int y);
    }

    private record Row(String name, String time, int color, Icon icon) {}

    private static Icon icon(ItemStack stack) {
        return (c, y) -> {
            c.getMatrices().push();
            c.getMatrices().translate(14f, (float) y, 0f);
            c.getMatrices().scale(0.625f, 0.625f, 1f);
            c.drawItem(stack, 0, 0);
            c.getMatrices().pop();
        };
    }

    private static String roman(int n) {
        String[] names = {"I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};
        return n >= 1 && n <= names.length ? names[n - 1] : String.valueOf(n);
    }

    /** When a cooldown was first seen and how much of it was left then. */
    private static final java.util.Map<net.minecraft.item.Item, float[]> started = new java.util.HashMap<>();
    private static final long origin = System.currentTimeMillis();

    /** The game only tells the share left, so the seconds come from how fast it shrinks. */
    private static String timeLeft(net.minecraft.item.Item item, float left) {
        float now = (System.currentTimeMillis() - origin) / 1000f;
        float[] first = started.get(item);
        if (first == null || left > first[0] + 0.01f) started.put(item, first = new float[]{left, now});
        float gone = first[0] - left;
        if (gone < 0.02f) return Math.round(left * 100) + "%";
        int seconds = (int) Math.ceil(left * (now - first[1]) / gone);
        return String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
    }

    /** A titled card: icon and name on top, then rows with a coloured mark, an icon and the time. */
    private static void card(DrawContext c, int id, String title, boolean watch, List<Row> rows) {
        if (rows.isEmpty()) return;
        int wide = 0;
        for (Row r : rows) wide = Math.max(wide, Draw.width(r.name) + Draw.width(r.time));
        int w = Math.max(104, wide + 46), h = 25 + rows.size() * 15;
        open(c, id, w, h);
        if (watch) {
            Draw.ring(c, 13, 12.5f, 4.5f, 1.2f, Config.accent());
            Draw.round(c, 12.4f, 9.5f, 1.2f, 3.5f, 0.6f, Config.accent());
            Draw.round(c, 11.5f, 5.5f, 3, 1.2f, 0.6f, Config.accent());
        } else {
            for (int i = 0; i < 5; i++) Draw.round(c, 13 - i * 0.8f - 0.4f, 6 + i * 1.3f, 0.8f + i * 1.6f, 1.4f, 0.5f, Config.accent());
            Draw.round(c, 8.6f, 10, 8.8f, 8, 4, Config.accent());
            Draw.round(c, 11, 13, 4, 4, 2, 0xFF151622);
        }
        Draw.text(c, title, 23, 7, Draw.WHITE);
        for (int i = 0; i < rows.size(); i++) {
            Row r = rows.get(i);
            int y = 23 + i * 15;
            Draw.round(c, 8, y, 1.5f, 10, 0.7f, r.color);
            r.icon.draw(c, y);
            Draw.text(c, r.name, 28, y + 1, 0xFFC9C7D8);
            Draw.text(c, r.time, w - 8 - Draw.width(r.time), y + 1, Draw.WHITE);
        }
        Draw.end(c);
    }

    private static void open(DrawContext c, int id, int w, int h) {
        open(c, id, w, h, false);
    }

    /** Places a panel, draws its blurred background and moves drawing into its own coordinates. */
    private static void open(DrawContext c, int id, int w, int h, boolean bare) {
        float k = Config.size[id];
        Config.use("p" + id);
        int[] b = BOUNDS[id];
        b[2] = Math.round(w * k);
        b[3] = Math.round(h * k);
        b[0] = Math.round(Config.pos[id][0] * Math.max(0, c.getScaledWindowWidth() - b[2]));
        b[1] = Math.round(Config.pos[id][1] * Math.max(0, c.getScaledWindowHeight() - b[3]));
        // Zooms in from the middle while appearing
        float e = appear[id];
        float zoom = 0.6f + 0.4f * e;
        Draw.begin(c, Math.round(b[0] + b[2] * (1 - zoom) / 2), Math.round(b[1] + b[3] * (1 - zoom) / 2), k * zoom);
        Draw.alpha = e;
        Draw.rounding(Config.num("round" + id, Config.num("round", 0.5f)));
        if (bare) return;
        Draw.shadow(c, w, h, 8, Config.num("sh" + id, 0.45f), 2f + Config.num("shb" + id, 0.5f) * 16f);
        Draw.blur(c, 0, 0, w, h, 8, Math.max(Config.blur[id], 1f - e));
        Draw.round(c, 0, 0, w, h, 8, Config.background(Config.opacity[id]));
    }

    private static void row(DrawContext c, int y, String left, String right) {
        Draw.text(c, Draw.fit(left, 90), 8, y, Draw.WHITE);
        Draw.text(c, right, 132 - Draw.width(right), y, Draw.MUTED);
    }
}
