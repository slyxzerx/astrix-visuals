package com.astrix;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

public class AstrixClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        Config.load();
        ChatEditor.register();
        Spotify.start();
        Sky.register();
        TargetEsp.register();
        Anim.register();
        KeyBinding menu = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "Astrix: меню", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, "Astrix"));
        KeyBinding hud = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "Astrix: HUD", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_Y, "Astrix"));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            World.tick(client);
            Extras.tick(client);
            while (menu.wasPressed()) client.setScreen(new MenuScreen());
            while (hud.wasPressed()) {
                Config.hud = !Config.hud;
                Config.save();
            }
        });
        HudRenderCallback.EVENT.register((context, tickCounter) -> Hud.render(context));
    }
}
