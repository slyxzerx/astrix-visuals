package com.astrix;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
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
        int accent = Config.accent();
        boolean editing = mc.currentScreen instanceof ChatScreen;
        extraPanels(c, mc, player, accent, editing);
        creator(c);

        if (Config.on[Config.BRAND]) {
            PlayerListEntry entry = mc.getNetworkHandler() == null ? null
                    : mc.getNetworkHandler().getPlayerListEntry(player.getUuid());
            int ping = entry == null ? 0 : entry.getLatency();
            String info = player.getName().getString() + "   " + mc.getCurrentFps() + " fps   " + ping + " ms";
            int brand = Draw.width("Astrix");
            int w = 28 + brand + 14 + Draw.width(info) + 10;
            open(c, Config.BRAND, w, 22);
            Images.logo(c, 7, 2, 18, Config.size[Config.BRAND]);
            Draw.text(c, "Astrix", 28, 6, accent);
            Draw.text(c, info, 28 + brand + 14, 6, Draw.WHITE);
            Draw.end(c);
        }

        if (Config.on[Config.COORDS]) {
            double dx = player.getX() - player.prevX;
            double dz = player.getZ() - player.prevZ;
            String coords = "X " + player.getBlockX() + "   Y " + player.getBlockY() + "   Z " + player.getBlockZ();
            String speed = String.format(Locale.ROOT, "%.1f блок/с", Math.sqrt(dx * dx + dz * dz) * 20);
            int cw = Draw.width(coords);
            open(c, Config.COORDS, cw + Draw.width(speed) + 28, 20);
            Draw.text(c, coords, 8, 5, Draw.WHITE);
            Draw.text(c, speed, 20 + cw, 5, accent);
            Draw.end(c);
        }

        if (Config.on[Config.KEYS]) {
            open(c, Config.KEYS, 140, 46);
            Draw.text(c, "Горячие клавиши", 8, 6, accent);
            row(c, 19, "HUD", "Y");
            row(c, 31, "Меню", "RSHIFT");
            Draw.end(c);
        }

        if (Config.on[Config.EFFECTS]) {
            List<String[]> rows = new ArrayList<>();
            List<StatusEffectInstance> effects = new ArrayList<>();
            for (StatusEffectInstance effect : player.getStatusEffects()) {
                if (!effect.shouldShowIcon()) continue;
                effects.add(effect);
                int seconds = effect.getDuration() / 20;
                String time = effect.isInfinite() ? "∞" : String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
                String name = effect.getEffectType().value().getName().getString();
                if (effect.getAmplifier() > 0) name += " " + (effect.getAmplifier() + 1);
                rows.add(new String[]{name, time});
            }
            if (rows.isEmpty() && editing) rows.add(new String[]{"Пример эффекта", "1:00"});
            if (!rows.isEmpty()) {
                open(c, Config.EFFECTS, 150, 22 + rows.size() * 18);
                Draw.text(c, "Potions", 8, 6, accent);
                for (int i = 0; i < rows.size(); i++) {
                    int y = 19 + i * 18;
                    Draw.round(c, 6, y, 16, 16, 5, 0x22FFFFFF);
                    if (i < effects.size()) {
                        c.drawSpriteStretched(RenderLayer::getGuiTextured,
                                mc.getStatusEffectSpriteManager().getSprite(effects.get(i).getEffectType()), 7, y + 1, 14, 14);
                    }
                    Draw.text(c, Draw.fit(rows.get(i)[0], 80), 27, y + 4, Draw.WHITE);
                    Draw.text(c, rows.get(i)[1], 142 - Draw.width(rows.get(i)[1]), y + 4, Draw.MUTED);
                }
                Draw.end(c);
            }
        }

        if (Config.on[Config.SPOTIFY] && (Spotify.running || editing)) {
            open(c, Config.SPOTIFY, 190, 68);
            Draw.round(c, 6, 6, 42, 42, 8, 0x33FFFFFF);
            if (Spotify.art.isEmpty()) Draw.text(c, "♪", 24, 22, accent);
            else Images.art(c, Spotify.art, 7, 7, 40, Config.size[Config.SPOTIFY]);
            String song = Spotify.song.isEmpty() ? "Включите музыку" : Spotify.song;
            Draw.text(c, Draw.fit(song, 106), 54, 8, Draw.WHITE);
            for (int i = 0; i < 6; i++) {
                double wave = Math.abs(Math.sin(System.currentTimeMillis() / (110.0 + i * 37) + i));
                float bar = Spotify.playing ? 2 + (float) (wave * 9) : 2;
                Draw.round(c, 164 + i * 3.5f, 17 - bar, 2.5f, bar, 1, accent);
            }
            for (int i = 0; i < BUTTONS.length; i++) {
                String label = i == 1 && !Spotify.playing ? "▶" : BUTTONS[i];
                int bx = 54 + i * 26;
                Draw.round(c, bx, 24, 22, 22, 11, i == 1 ? accent : 0x2AFFFFFF);
                Draw.text(c, label, bx + (22 - Draw.width(label)) / 2, 30, i == 1 ? 0xFF100C24 : Draw.WHITE);
            }
            float done = Spotify.progress();
            Draw.round(c, 8, 54, 174, 3, 1.5f, 0x33FFFFFF);
            if (done > 0) Draw.round(c, 8, 54, 174 * done, 3, 1.5f, accent);
            Draw.round(c, 8 + 174 * done - 3, 52.5f, 6, 6, 3, Draw.WHITE);
            Draw.text(c, Spotify.clock(done), 8, 58, Draw.MUTED);
            Draw.text(c, Spotify.clock(1f), 182 - Draw.width(Spotify.clock(1f)), 58, Draw.MUTED);
            Draw.end(c);
        }
    }

    private static void extraPanels(DrawContext c, MinecraftClient mc, ClientPlayerEntity player, int accent, boolean editing) {
        var inventory = player.getInventory();

        if (Config.on[Config.ARMOR]) {
            boolean vertical = (int) Config.num("armor.style", 0) == 1;
            open(c, Config.ARMOR, vertical ? 30 : 96, vertical ? 112 : 34);
            for (int i = 0; i < 4; i++) {
                ItemStack stack = inventory.armor.get(3 - i);
                int x = vertical ? 6 : 6 + i * 22;
                int y = vertical ? 4 + i * 27 : 4;
                Draw.round(c, x, y, 18, 18, 5, 0x1CFFFFFF);
                if (stack.isEmpty()) continue;
                c.drawItem(stack, x + 1, y + 1);
                if (stack.isDamageable()) {
                    float left = 1f - stack.getDamage() / (float) stack.getMaxDamage();
                    Draw.round(c, x, y + 21, 18, 3, 1.5f, 0x33FFFFFF);
                    Draw.round(c, x, y + 21, 18 * left, 3, 1.5f, java.awt.Color.HSBtoRGB(left * 0.33f, 0.7f, 1f) | 0xFF000000);
                }
            }
            Draw.end(c);
        }

        if (Config.on[Config.TARGET]) {
            Entity looked = mc.targetedEntity;
            if (looked == null && System.currentTimeMillis() - Combat.hitTime < 3000) looked = Combat.target;
            LivingEntity target = looked instanceof LivingEntity living && living.isAlive() && !living.isInvisible()
                    && player.canSee(living) ? living : editing ? player : null;
            if (target != null) {
                open(c, Config.TARGET, 140, 40);
                Draw.round(c, 5, 5, 30, 30, 7, 0x22FFFFFF);
                if (target instanceof AbstractClientPlayerEntity other) {
                    PlayerSkinDrawer.draw(c, other.getSkinTextures(), 8, 8, 24);
                } else {
                    Images.logo(c, 9, 9, 22, Config.size[Config.TARGET]);
                }
                Draw.text(c, Draw.fit(target.getName().getString(), 96), 40, 7, Draw.WHITE);
                float health = target.getHealth() + target.getAbsorptionAmount();
                Draw.text(c, String.format(Locale.ROOT, "%.1f HP", health), 40, 18, Draw.MUTED);
                Draw.round(c, 40, 31, 94, 4, 2, 0x33FFFFFF);
                Draw.round(c, 40, 31, 94 * Math.min(1f, target.getHealth() / target.getMaxHealth()), 4, 2, accent);
                Draw.end(c);
            }
        }

        if (Config.on[Config.KEYSTROKES]) {
            var o = mc.options;
            open(c, Config.KEYSTROKES, 70, 82);
            key(c, 25, 4, 20, "W", o.forwardKey.isPressed());
            key(c, 3, 26, 20, "A", o.leftKey.isPressed());
            key(c, 25, 26, 20, "S", o.backKey.isPressed());
            key(c, 47, 26, 20, "D", o.rightKey.isPressed());
            key(c, 3, 48, 31, "ЛКМ", o.attackKey.isPressed());
            key(c, 36, 48, 31, "ПКМ", o.useKey.isPressed());
            Draw.round(c, 3, 70, 64, 8, 3, o.jumpKey.isPressed() ? accent : 0x2AFFFFFF);
            Draw.end(c);
        }

        if (Config.on[Config.COOLDOWNS]) {
            List<String[]> rows = new ArrayList<>();
            List<Object> seen = new ArrayList<>();
            for (int i = 0; i < inventory.size(); i++) {
                ItemStack stack = inventory.getStack(i);
                if (stack.isEmpty() || seen.contains(stack.getItem())) continue;
                seen.add(stack.getItem());
                float left = player.getItemCooldownManager().getCooldownProgress(stack, 0f);
                if (left > 0) rows.add(new String[]{stack.getName().getString(), Math.round(left * 100) + "%"});
            }
            list(c, Config.COOLDOWNS, "Cooldowns", rows, editing);
        }

        if (Config.on[Config.TNT]) {
            List<String[]> rows = new ArrayList<>();
            for (Entity e : mc.world.getEntities()) {
                if (e instanceof TntEntity tnt && rows.size() < 4 && player.canSee(tnt)) {
                    rows.add(new String[]{"TNT " + (int) player.distanceTo(tnt) + " м",
                            String.format(Locale.ROOT, "%.1f с", tnt.getFuse() / 20f)});
                }
            }
            list(c, Config.TNT, "TNT Timer", rows, editing);
        }

        if (Config.on[Config.SATURATION]) {
            float saturation = player.getHungerManager().getSaturationLevel();
            bar(c, Config.SATURATION, "Saturation", String.format(Locale.ROOT, "%.1f", saturation), saturation / 20f);
        }

        if (Config.on[Config.INVENTORY]) {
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

        if (Config.on[Config.TOTEMS]) {
            int totems = 0;
            for (int i = 0; i < inventory.size(); i++) {
                if (inventory.getStack(i).isOf(Items.TOTEM_OF_UNDYING)) totems += inventory.getStack(i).getCount();
            }
            open(c, Config.TOTEMS, 44, 24);
            c.drawItem(new ItemStack(Items.TOTEM_OF_UNDYING), 4, 4);
            Draw.text(c, "x" + totems, 24, 8, totems == 0 ? 0xFFFF6B6B : Draw.WHITE);
            Draw.end(c);
        }

        if (Config.on[Config.FALL]) {
            int damage = player.fallDistance > 3 ? (int) Math.ceil(player.fallDistance - 3) : 0;
            if (damage > 0 || editing) bar(c, Config.FALL, "Fall Damage", damage + " HP", damage / 20f);
        }

        if (Config.on[Config.HITS]) {
            String range = Combat.hits == 0 ? "—" : String.format(Locale.ROOT, "%.2f м", Combat.range);
            list(c, Config.HITS, "Hits", new ArrayList<>(List.of(new String[]{"Всего", String.valueOf(Combat.hits)},
                    new String[]{"Дистанция", range})), editing);
        }

        if (Config.on[Config.PROGRESS] && (player.isUsingItem() || editing)) {
            int total = player.isUsingItem() ? player.getActiveItem().getMaxUseTime(player) : 1;
            float done = player.isUsingItem() && total < 1200 ? 1f - player.getItemUseTimeLeft() / (float) total : 0.6f;
            bar(c, Config.PROGRESS, "Use", Math.round(done * 100) + "%", done);
        }

        if (Config.on[Config.COMBO] && (Combat.combo > 1 || editing)) {
            bar(c, Config.COMBO, "Combo", "x" + Math.max(Combat.combo, 1),
                    1f - (System.currentTimeMillis() - Combat.hitTime) / 3000f);
        }

        if (Config.flag("hitRange") && System.currentTimeMillis() - Combat.hitTime < 1500) {
            String text = String.format(Locale.ROOT, "%.2f м", Combat.range);
            Draw.text(c, text, c.getScaledWindowWidth() / 2 - Draw.width(text) / 2, c.getScaledWindowHeight() / 2 + 10, accent);
        }

        float threshold = 4f + Features.value("lowHp", 0) * 10f;
        if (Config.flag("lowHp") && player.getHealth() <= threshold) {
            float strength = 0.3f + Features.value("lowHp", 1) * 0.7f;
            if (Features.style("lowHp") == 1) strength *= 0.55f + 0.45f * (float) Math.sin(System.currentTimeMillis() / 180.0);
            int w = c.getScaledWindowWidth();
            int h = c.getScaledWindowHeight();
            for (int i = 0; i < 24; i++) {
                int color = ((int) (strength * 90 * (1 - i / 24f)) << 24) | 0xFF2020;
                c.fill(i * 2, 0, i * 2 + 2, h, color);
                c.fill(w - i * 2 - 2, 0, w - i * 2, h, color);
                c.fill(48, i * 2, w - 48, i * 2 + 2, color);
                c.fill(48, h - i * 2 - 2, w - 48, h - i * 2, color);
            }
        }
    }

    /** Signature in the bottom right corner. */
    public static void creator(DrawContext c) {
        String text = Config.text("creator", "Creator: slyxzerx");
        if (text.isBlank()) return;
        Draw.text(c, text, c.getScaledWindowWidth() - Draw.width(text) - 5, c.getScaledWindowHeight() - 13,
                (Config.accent() & 0xFFFFFF) | 0xC0000000);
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

    /** Places a panel, draws its blurred background and moves drawing into its own coordinates. */
    private static void open(DrawContext c, int id, int w, int h) {
        float k = Config.size[id];
        int[] b = BOUNDS[id];
        b[2] = Math.round(w * k);
        b[3] = Math.round(h * k);
        b[0] = Math.round(Config.pos[id][0] * Math.max(0, c.getScaledWindowWidth() - b[2]));
        b[1] = Math.round(Config.pos[id][1] * Math.max(0, c.getScaledWindowHeight() - b[3]));
        Draw.begin(c, b[0], b[1], k);
        Draw.shadow(c, w, h, 6, Config.num("sh" + id, 0.45f), 2f + Config.num("shb" + id, 0.5f) * 16f);
        Draw.blur(c, 0, 0, w, h, 6, Config.blur[id]);
        Draw.round(c, 0, 0, w, h, 6, Config.background(Config.opacity[id]));
    }

    private static void row(DrawContext c, int y, String left, String right) {
        Draw.text(c, Draw.fit(left, 90), 8, y, Draw.WHITE);
        Draw.text(c, right, 132 - Draw.width(right), y, Draw.MUTED);
    }
}
