package com.astrix;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

public class AstrixClient implements ClientModInitializer {
    public static boolean zoomHeld() {
        var mc = net.minecraft.client.MinecraftClient.getInstance();
        return mc.currentScreen == null
                && InputUtil.isKeyPressed(mc.getWindow().getHandle(), (int) Config.num("zoomKey", GLFW.GLFW_KEY_C));
    }

    @Override
    public void onInitializeClient() {
        Config.load();
        ChatEditor.register();
        Spotify.start();
        Sky.register();
        FogBlur.register();
        WorldFx.register();
        Combat.register();
        Anim.register();
        KeyBinding menu = bind("Astrix: меню", GLFW.GLFW_KEY_RIGHT_SHIFT);
        KeyBinding hud = bind("Astrix: HUD", GLFW.GLFW_KEY_Y);

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.currentScreen instanceof net.minecraft.client.gui.screen.TitleScreen) client.setScreen(new MainMenu());
            Extras.tick(client);
            Binds.tick(client);
            Fonts.trim();
            Combat.tick(client);
            WorldFx.tick(client);
            while (menu.wasPressed()) client.setScreen(new MenuScreen());
            while (hud.wasPressed()) {
                Config.hud = !Config.hud;
                Config.save();
            }
        });
        HudRenderCallback.EVENT.register((context, tickCounter) -> Hud.render(context));
        net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.START.register(
                context -> Extras.enchant(net.minecraft.client.MinecraftClient.getInstance()));
    }

    private static KeyBinding bind(String name, int key) {
        return KeyBindingHelper.registerKeyBinding(new KeyBinding(name, InputUtil.Type.KEYSYM, key, "Astrix"));
    }
}
