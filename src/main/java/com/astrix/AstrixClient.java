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
        net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (screen instanceof net.minecraft.client.gui.screen.GameMenuScreen) {
                net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.afterRender(screen).register((s, context, mx, my, delta) ->
                        Draw.text(context, "Astrix Visuals " + net.minecraft.SharedConstants.getGameVersion().getName(),
                                6, s.height - 14, Draw.WHITE));
            }
            if (screen instanceof net.minecraft.client.gui.screen.option.OptionsScreen) {
                net.fabricmc.fabric.api.client.screen.v1.Screens.getButtons(screen).add(
                        net.minecraft.client.gui.widget.ButtonWidget.builder(net.minecraft.text.Text.literal("Цвет главного фона"),
                                b -> client.setScreen(new BackgroundScreen(screen))).dimensions(6, h - 26, 130, 20).build());
            }
        });
        KeyBinding menu = bind("Astrix: меню", GLFW.GLFW_KEY_RIGHT_SHIFT);
        KeyBinding hud = bind("Astrix: HUD", GLFW.GLFW_KEY_Y);

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.currentScreen instanceof net.minecraft.client.gui.screen.TitleScreen) client.setScreen(new MainMenu());
            FreeLook.tick(client);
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
