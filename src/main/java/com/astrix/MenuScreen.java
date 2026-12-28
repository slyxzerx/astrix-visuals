package com.astrix;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import org.lwjgl.PointerBuffer;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

public class MenuScreen extends Screen {
    private static final int W = 380;
    private static final int H = 220;
    private static final String[] TABS = {"Visuals", "HUD", "Utilities", "Friends", "World"};
    private static final int[][] MODULES = {
            {Config.BRAND, Config.HOTBAR},
            {Config.COORDS, Config.KEYS, Config.EFFECTS},
            {Config.SPOTIFY}};
    private static int tab = 0;
    private int slider = -1;
    private TextFieldWidget field;

    public MenuScreen() {
        super(Text.literal("Astrix"));
    }

    private int left() {
        return (width - W) / 2;
    }

    private int top() {
        return (height - H) / 2;
    }

    @Override
    protected void init() {
        field = new TextFieldWidget(textRenderer, left() + 112, top() + 50, 180, 16, Text.literal("Ник друга"));
        field.setMaxLength(16);
        field.visible = tab == 3;
        addDrawableChild(field);
    }

    @Override
    public void render(DrawContext c, int mouseX, int mouseY, float delta) {
        renderBackground(c, mouseX, mouseY, delta);
        int x = left();
        int y = top();
        int accent = Config.accent();
        Draw.round(c, x, y, W, H, 10, 0xEE0E0D1A);
        Draw.round(c, x, y, 100, H, 10, 0x22000000);
        Images.logo(c, x + 8, y + 8, 24, 1f);
        Draw.text(c, "Astrix", x + 36, y + 15, Draw.WHITE);
        for (int i = 0; i < TABS.length; i++) {
            int ty = y + 42 + i * 22;
            if (i == tab) Draw.round(c, x + 8, ty, 84, 18, 6, (accent & 0xFFFFFF) | 0x55000000);
            Draw.text(c, TABS[i], x + 16, ty + 5, i == tab ? Draw.WHITE : Draw.MUTED);
        }

        // Profile in the top right corner
        String name = client.getSession().getUsername();
        int nameWidth = Draw.width(name);
        Images.avatar(c, x + W - 34, y + 8, 24);
        Draw.text(c, name, x + W - 40 - nameWidth, y + 11, Draw.WHITE);
        Draw.text(c, "ID: " + name, x + W - 40 - Draw.width("ID: " + name), y + 22, Draw.MUTED);

        if (tab < 3) {
            for (int i = 0; i < MODULES[tab].length; i++) {
                int id = MODULES[tab][i];
                int my = y + 44 + i * 30;
                Draw.round(c, x + 112, my, W - 124, 25, 6, 0x14FFFFFF);
                Draw.text(c, Config.NAMES[id], x + 120, my + 8, Draw.WHITE);
                Draw.round(c, x + W - 48, my + 6.5f, 28, 12, 6, Config.on[id] ? accent : 0xFF3B3853);
                Draw.round(c, x + W - 46 + (Config.on[id] ? 16 : 0), my + 8.5f, 8, 8, 4, 0xFFFFFFFF);
            }
            Draw.text(c, "ПКМ по модулю: настройки", x + 112, y + H - 18, Draw.MUTED);
        } else if (tab == 4) {
            int hours = (int) (Config.time * 24000 / 1000 + 6) % 24;
            world(c, x + 112, y + 44, "Своё время: " + hours + ":00", Config.customTime, Config.time);
            world(c, x + 112, y + 96, "Свой дождь: " + Math.round(Config.rain * 100) + "%", Config.customRain, Config.rain);
        } else {
            Draw.round(c, x + 298, y + 49, 70, 18, 6, accent);
            Draw.text(c, "Добавить", x + 333 - Draw.width("Добавить") / 2, y + 54, 0xFF100C24);
            for (int i = 0; i < Math.min(6, Config.friends.size()); i++) {
                String friend = Config.friends.get(i);
                int fy = y + 74 + i * 22;
                boolean online = client.getNetworkHandler() != null && client.getNetworkHandler().getPlayerListEntry(friend) != null;
                Draw.round(c, x + 112, fy, W - 124, 19, 6, 0x14FFFFFF);
                Draw.round(c, x + 119, fy + 7, 5, 5, 2.5f, online ? 0xFF4ADE80 : 0xFF6B6785);
                Draw.text(c, friend, x + 130, fy + 5, Draw.WHITE);
                Draw.text(c, "Написать", x + W - 82, fy + 5, accent);
                Draw.text(c, "✕", x + W - 24, fy + 5, Draw.MUTED);
            }
        }
        Draw.round(c, x + 8, y + H - 26, 84, 18, 6, 0x14FFFFFF);
        Draw.text(c, "Аватарка", x + 50 - Draw.width("Аватарка") / 2, y + H - 21, Draw.WHITE);

        if (field.visible) field.render(c, mouseX, mouseY, delta);
        Popup.render(c);
    }

    private void world(DrawContext c, int x, int y, String label, boolean enabled, float value) {
        Draw.round(c, x, y, W - 124, 46, 6, 0x14FFFFFF);
        Draw.text(c, label, x + 8, y + 8, Draw.WHITE);
        Draw.round(c, x + W - 160, y + 6.5f, 28, 12, 6, enabled ? Config.accent() : 0xFF3B3853);
        Draw.round(c, x + W - 158 + (enabled ? 16 : 0), y + 8.5f, 8, 8, 4, 0xFFFFFFFF);
        Draw.round(c, x + 8, y + 31, 240, 4, 2, 0xFF3B3853);
        Draw.round(c, x + 8 + 240 * value - 4, y + 29, 8, 8, 4, Config.accent());
    }

    private void slide(double mouseX) {
        if (slider < 0) return;
        float v = (float) Math.max(0, Math.min(1, (mouseX - left() - 120) / 240));
        if (slider == 0) Config.time = v;
        else Config.rain = v;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (Popup.click(mouseX, mouseY, button)) return true;
        int x = left();
        int y = top();
        if (inside(mouseX, mouseY, x + W - 34, y + 8, 24, 24) || inside(mouseX, mouseY, x + 8, y + H - 26, 84, 18)) {
            chooseAvatar();
            return true;
        }
        for (int i = 0; i < TABS.length; i++) {
            if (inside(mouseX, mouseY, x + 8, y + 42 + i * 22, 84, 18)) {
                tab = i;
                field.visible = tab == 3;
                return true;
            }
        }
        if (tab == 4) {
            for (int i = 0; i < 2; i++) {
                int wy = y + 44 + i * 52;
                if (inside(mouseX, mouseY, x + 112, wy, W - 124, 22)) {
                    if (i == 0) Config.customTime = !Config.customTime;
                    else Config.customRain = !Config.customRain;
                    Config.save();
                    return true;
                }
                if (inside(mouseX, mouseY, x + 112, wy + 24, W - 124, 20)) {
                    slider = i;
                    slide(mouseX);
                    return true;
                }
            }
        } else if (tab < 3) {
            for (int i = 0; i < MODULES[tab].length; i++) {
                int id = MODULES[tab][i];
                if (!inside(mouseX, mouseY, x + 112, y + 44 + i * 30, W - 124, 25)) continue;
                if (button == 1) Popup.open(id, mouseX, mouseY, width, height);
                else {
                    Config.on[id] = !Config.on[id];
                    Config.save();
                }
                return true;
            }
        } else {
            if (inside(mouseX, mouseY, x + 298, y + 49, 70, 18)) {
                addFriend();
                return true;
            }
            for (int i = 0; i < Math.min(6, Config.friends.size()); i++) {
                int fy = y + 74 + i * 22;
                if (inside(mouseX, mouseY, x + W - 86, fy, 56, 19)) {
                    client.setScreen(new ChatScreen("/msg " + Config.friends.get(i) + " "));
                    return true;
                }
                if (inside(mouseX, mouseY, x + W - 28, fy, 16, 19)) {
                    Config.friends.remove(i);
                    Config.save();
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private void addFriend() {
        String name = field.getText().trim();
        if (name.matches("[A-Za-z0-9_]{3,16}") && !Config.friends.contains(name)) {
            Config.friends.add(name);
            Config.save();
            field.setText("");
        }
    }

    private void chooseAvatar() {
        var game = client;
        new Thread(() -> {
            try (MemoryStack stack = MemoryStack.stackPush()) {
                PointerBuffer filters = stack.mallocPointer(3);
                filters.put(stack.UTF8("*.png")).put(stack.UTF8("*.jpg")).put(stack.UTF8("*.jpeg")).flip();
                String path = TinyFileDialogs.tinyfd_openFileDialog("Astrix: аватарка", "", filters, "PNG, JPG", false);
                if (path != null) game.execute(() -> {
                    Config.avatar = path;
                    Config.save();
                });
            }
        }, "astrix-avatar").start();
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        Popup.drag(mouseX);
        slide(mouseX);
        return super.mouseDragged(mouseX, mouseY, button, deltaX, deltaY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        slider = -1;
        if (Popup.release()) return true;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_RIGHT_SHIFT) {
            close();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ENTER && field.isFocused()) {
            addFriend();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void removed() {
        Popup.close();
        Config.save();
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
