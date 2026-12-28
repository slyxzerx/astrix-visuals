package com.astrix;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import net.minecraft.util.Util;
import org.lwjgl.PointerBuffer;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

import java.util.ArrayList;
import java.util.List;

public class MenuScreen extends Screen {
    private static final int W = 380;
    private static final int H = 220;
    private static final String[] TABS = {"Visuals", "HUD", "Utilities", "Friends"};
    private static final String[] ANIMATIONS = {"Зум", "Слева", "Снизу", "Без анимации"};
    private static final int ROWS = 6;
    private static int tab = 0;
    private int scroll = 0;
    private Row sliding;
    private TextFieldWidget field;
    private final long opened = Util.getMeasuringTimeMs();

    /** module >= 0: HUD module; otherwise a switch stored under key, optionally with a slider. */
    private record Row(String label, int module, String key, String slider) {}

    public MenuScreen() {
        super(Text.literal("Astrix"));
    }

    private static Row module(int id) {
        return new Row(Config.NAMES[id], id, null, null);
    }

    private static Row flag(String label, String key) {
        return new Row(label, -1, key, null);
    }

    private List<Row> rows() {
        List<Row> rows = new ArrayList<>();
        if (tab == 0) {
            rows.add(module(Config.BRAND));
            rows.add(module(Config.HOTBAR));
            rows.add(new Row("Своё время", -1, "time", "time"));
            rows.add(new Row("Свой дождь", -1, "rain", "rain"));
            rows.add(new Row("Небо: " + Sky.NAMES[(int) Config.num("sky", 0)], -1, "sky", null));
            rows.add(new Row("Туман в цвет", -1, "fog", "fogDistance"));
            rows.add(new Row("Target ESP: " + TargetEsp.NAMES[(int) Config.num("espStyle", 0)], -1, "targetEsp", null));
        } else if (tab == 1) {
            rows.add(module(Config.COORDS));
            rows.add(module(Config.KEYS));
            rows.add(module(Config.EFFECTS));
        } else if (tab == 2) {
            rows.add(module(Config.SPOTIFY));
            rows.add(flag("Full Bright", "fullBright"));
            rows.add(flag("Анимация F5", "animF5"));
            rows.add(flag("Анимация чата", "animChat"));
            rows.add(flag("Анимация инвентаря", "animInventory"));
            rows.add(flag("Анимация меню ESC", "animEsc"));
            rows.add(flag("Убрать тряску", "noShake"));
            rows.add(flag("Убрать тошноту", "noNausea"));
            rows.add(flag("Убрать эффект скорости", "noSpeed"));
            rows.add(flag("Убрать пульсацию тьмы", "noDarkness"));
            rows.add(flag("Убрать затемнение краёв", "noVignette"));
            rows.add(flag("Убрать огонь на экране", "noFire"));
            rows.add(flag("Убрать обледенение", "noFreeze"));
            rows.add(flag("Убрать скорборд", "noScoreboard"));
            rows.add(flag("Убрать полосы боссов", "noBossBar"));
        }
        return rows;
    }

    private static boolean enabled(Row r) {
        if (r.module >= 0) return Config.on[r.module];
        if (r.key.equals("time")) return Config.customTime;
        if (r.key.equals("rain")) return Config.customRain;
        return Config.flag(r.key);
    }

    private static float value(Row r) {
        if (r.slider.equals("time")) return Config.time;
        if (r.slider.equals("rain")) return Config.rain;
        return Config.num("fogDistance", 0.3f);
    }

    private int left() {
        return (width - W) / 2;
    }

    private int top() {
        return (height - H) / 2;
    }

    @Override
    protected void init() {
        field = new TextFieldWidget(textRenderer, left() + 56, top() + 50, 230, 16, Text.literal("Ник друга"));
        field.setMaxLength(16);
        field.visible = tab == 3;
        addDrawableChild(field);
    }

    @Override
    public void render(DrawContext c, int mouseX, int mouseY, float delta) {
        renderBackground(c, mouseX, mouseY, delta);
        int accent = Config.accent();
        double seconds = Util.getMeasuringTimeMs() / 1000.0;
        // Drifting particles behind the panel
        for (int i = 0; i < 70; i++) {
            float speed = 6 + i % 7 * 3;
            float px = (float) ((i * 97.3 + Math.sin(seconds * 0.6 + i) * 14) % Math.max(1, width));
            float py = height - (float) ((seconds * speed + i * 53) % (height + 10));
            float size = 1.5f + i % 3;
            Draw.round(c, px, py, size, size, size / 2, (accent & 0xFFFFFF) | 0x66000000);
        }

        int x = left();
        int y = top();
        int style = (int) Config.num("menuAnim", 0);
        float t = Anim.ease(opened, 260);
        c.getMatrices().push();
        if (style == 0) {
            float k = 0.8f + 0.2f * t;
            c.getMatrices().translate(width / 2f * (1 - k), height / 2f * (1 - k), 0f);
            c.getMatrices().scale(k, k, 1f);
        } else if (style == 1) {
            c.getMatrices().translate(-(1 - t) * (x + W), 0f, 0f);
        } else if (style == 2) {
            c.getMatrices().translate(0f, (1 - t) * (height - y), 0f);
        }

        Draw.round(c, x, y, W, H, 12, 0xEE0E0D1A);
        Draw.round(c, x, y, 44, H, 12, 0x2A000000);
        Images.logo(c, x + 10, y + 8, 24, 1f);
        Draw.text(c, "Astrix", x + 54, y + 10, Draw.WHITE);
        Draw.text(c, TABS[tab], x + 54, y + 22, accent);

        String name = client.getSession().getUsername();
        Images.avatar(c, x + W - 34, y + 8, 24);
        Draw.text(c, name, x + W - 40 - Draw.width(name), y + 11, Draw.WHITE);
        Draw.text(c, "ID: " + name, x + W - 40 - Draw.width("ID: " + name), y + 22, Draw.MUTED);

        ItemStack[] icons = {new ItemStack(Items.ENDER_EYE), new ItemStack(Items.COMPASS),
                new ItemStack(Items.REDSTONE), new ItemStack(Items.PLAYER_HEAD)};
        int hovered = -1;
        for (int i = 0; i < TABS.length; i++) {
            int ty = y + 42 + i * 30;
            if (inside(mouseX, mouseY, x + 9, ty, 26, 26)) hovered = i;
            if (i == tab || hovered == i) Draw.round(c, x + 9, ty, 26, 26, 8, (accent & 0xFFFFFF) | (i == tab ? 0x66000000 : 0x33000000));
            c.drawItem(icons[i], x + 14, ty + 5);
        }

        if (tab < 3) {
            List<Row> rows = rows();
            for (int i = 0; i < ROWS && scroll + i < rows.size(); i++) {
                Row r = rows.get(scroll + i);
                int ry = y + 42 + i * 28;
                Draw.round(c, x + 54, ry, W - 64, 24, 7, inside(mouseX, mouseY, x + 54, ry, W - 64, 24) ? 0x24FFFFFF : 0x14FFFFFF);
                Draw.text(c, r.label, x + 62, ry + 8, Draw.WHITE);
                if (r.slider != null) {
                    Draw.round(c, x + 200, ry + 10, 110, 4, 2, 0xFF3B3853);
                    Draw.round(c, x + 200 + 110 * value(r) - 4, ry + 8, 8, 8, 4, accent);
                }
                if (r.key != null && r.key.equals("sky")) {
                    Draw.text(c, "сменить ›", x + W - 18 - Draw.width("сменить ›"), ry + 8, accent);
                } else {
                    boolean on = enabled(r);
                    Draw.round(c, x + W - 46, ry + 6, 28, 12, 6, on ? accent : 0xFF3B3853);
                    Draw.round(c, x + W - 44 + (on ? 16 : 0), ry + 8, 8, 8, 4, 0xFFFFFFFF);
                }
            }
            if (rows.size() > ROWS) {
                float part = (H - 50) * ROWS / (float) rows.size();
                float offset = (H - 50 - part) * scroll / (rows.size() - ROWS);
                Draw.round(c, x + W - 6, y + 42 + offset, 2, part, 1, accent);
            }
        } else {
            Draw.round(c, x + 298, y + 49, 72, 18, 6, accent);
            Draw.text(c, "Добавить", x + 334 - Draw.width("Добавить") / 2, y + 54, 0xFF100C24);
            for (int i = 0; i < Math.min(6, Config.friends.size()); i++) {
                String friend = Config.friends.get(i);
                int fy = y + 74 + i * 22;
                boolean online = client.getNetworkHandler() != null && client.getNetworkHandler().getPlayerListEntry(friend) != null;
                Draw.round(c, x + 54, fy, W - 64, 19, 6, 0x14FFFFFF);
                Draw.round(c, x + 61, fy + 7, 5, 5, 2.5f, online ? 0xFF4ADE80 : 0xFF6B6785);
                Draw.text(c, friend, x + 72, fy + 5, Draw.WHITE);
                Draw.text(c, "Написать", x + W - 82, fy + 5, accent);
                Draw.text(c, "✕", x + W - 24, fy + 5, Draw.MUTED);
            }
        }

        String animation = "Открытие: " + ANIMATIONS[style];
        Draw.round(c, x + 54, y + H - 0, Draw.width(animation) + 16, 16, 6, 0xCC0E0D1A);
        Draw.text(c, animation, x + 62, y + H + 4, Draw.MUTED);
        if (field.visible) field.render(c, mouseX, mouseY, delta);
        if (hovered >= 0) {
            int ty = y + 46 + hovered * 30;
            Draw.round(c, x - Draw.width(TABS[hovered]) - 14, ty, Draw.width(TABS[hovered]) + 12, 18, 6, 0xF2141226);
            Draw.text(c, TABS[hovered], x - Draw.width(TABS[hovered]) - 8, ty + 5, Draw.WHITE);
        }
        c.getMatrices().pop();
        Popup.render(c);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (Popup.click(mouseX, mouseY, button)) return true;
        int x = left();
        int y = top();
        if (inside(mouseX, mouseY, x + W - 34, y + 8, 24, 24)) {
            chooseAvatar();
            return true;
        }
        if (inside(mouseX, mouseY, x + 54, y + H, 130, 16)) {
            Config.set("menuAnim", ((int) Config.num("menuAnim", 0) + 1) % ANIMATIONS.length);
            Config.save();
            return true;
        }
        for (int i = 0; i < TABS.length; i++) {
            if (inside(mouseX, mouseY, x + 9, y + 42 + i * 30, 26, 26)) {
                tab = i;
                scroll = 0;
                field.visible = tab == 3;
                return true;
            }
        }
        if (tab < 3) {
            List<Row> rows = rows();
            for (int i = 0; i < ROWS && scroll + i < rows.size(); i++) {
                Row r = rows.get(scroll + i);
                int ry = y + 42 + i * 28;
                if (!inside(mouseX, mouseY, x + 54, ry, W - 64, 24)) continue;
                if (r.slider != null && inside(mouseX, mouseY, x + 195, ry, 120, 24)) {
                    sliding = r;
                    slide(mouseX);
                } else if (r.module >= 0) {
                    if (button == 1) Popup.open(r.module, mouseX, mouseY, width, height);
                    else Config.on[r.module] = !Config.on[r.module];
                } else if (r.key.equals("targetEsp") && button == 1) {
                    Config.set("espStyle", ((int) Config.num("espStyle", 0) + 1) % TargetEsp.NAMES.length);
                } else if (r.key.equals("sky")) {
                    Config.set("sky", ((int) Config.num("sky", 0) + 1) % Sky.NAMES.length);
                } else if (r.key.equals("time")) {
                    Config.customTime = !Config.customTime;
                } else if (r.key.equals("rain")) {
                    Config.customRain = !Config.customRain;
                } else {
                    Config.toggle(r.key);
                }
                Config.save();
                return true;
            }
        } else {
            if (inside(mouseX, mouseY, x + 298, y + 49, 72, 18)) {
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

    private void slide(double mouseX) {
        if (sliding == null) return;
        float v = (float) Math.max(0, Math.min(1, (mouseX - left() - 200) / 110));
        if (sliding.slider.equals("time")) Config.time = v;
        else if (sliding.slider.equals("rain")) Config.rain = v;
        else Config.set("fogDistance", v);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        scroll = Math.max(0, Math.min(Math.max(0, rows().size() - ROWS), scroll - (int) Math.signum(vertical)));
        return true;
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
        sliding = null;
        Config.save();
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
