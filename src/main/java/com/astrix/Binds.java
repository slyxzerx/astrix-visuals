package com.astrix;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.InputUtil;

import java.util.HashSet;
import java.util.Set;

/** A key of its own for any switch in the menu. */
final class Binds {
    private static final Set<String> down = new HashSet<>();

    private static String id(Features.Feature f) {
        return "bind." + (f.key() != null ? f.key() : "panel" + f.panel());
    }

    static void set(Features.Feature f, int key) {
        Config.set(id(f), key);
        down.add(id(f));
        Config.save();
    }

    static String name(Features.Feature f) {
        int key = (int) Config.num(id(f), -1);
        return key < 0 ? "" : InputUtil.fromKeyCode(key, 0).getLocalizedText().getString();
    }

    static void tick(MinecraftClient client) {
        for (Features.Feature f : Features.ALL) {
            String id = id(f);
            int key = (int) Config.num(id, -1);
            if (key < 0) continue;
            boolean pressed = InputUtil.isKeyPressed(client.getWindow().getHandle(), key);
            if (!pressed) down.remove(id);
            else if (down.add(id) && client.currentScreen == null) f.toggle();
        }
    }
}
