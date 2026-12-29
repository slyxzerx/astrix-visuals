package com.astrix;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Util;
import net.minecraft.util.math.RotationAxis;
import org.lwjgl.PointerBuffer;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

import java.util.List;
import java.util.Locale;
import java.util.Random;

public class MenuScreen extends Screen {
    private static final int W = 420;
    private static final int H = 246;
    private static final int ROWS = 7;
    private static final String[] TABS = {"Visuals", "HUD", "Utilities", "Friends"};
    private static final String[] ICONS = {"visuals", "hud", "utilities", "friends"};
    private static final String[] ANIMATIONS = {"Зум", "Слева", "Снизу", "Сборка из частей", "Молния",
            "Чёрная дыра", "Антиматерия", "Глитч", "Без анимации"};
    private static final int FRIENDS = 3, SETTINGS = 4;
    private static int tab = 0;
    private int scroll = 0;
    private TextFieldWidget search;
    private TextFieldWidget friend;
    private long opened = Util.getMeasuringTimeMs();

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
        search = new TextFieldWidget(textRenderer, left() + 136, top() + 13, 130, 16, Text.literal("Поиск"));
        search.setPlaceholder(Text.literal("Поиск..."));
        search.setChangedListener(text -> scroll = 0);
        friend = new TextFieldWidget(textRenderer, left() + 56, top() + 46, 270, 16, Text.literal("Ник друга"));
        friend.setMaxLength(16);
        addDrawableChild(search);
        addDrawableChild(friend);
        show();
    }

    private void show() {
        boolean searching = !search.getText().isEmpty();
        friend.visible = tab == FRIENDS && !searching;
    }

    private List<Features.Feature> rows() {
        String query = search.getText().toLowerCase(Locale.ROOT).trim();
        return Features.ALL.stream()
                .filter(f -> query.isEmpty() ? f.tab() == tab : f.name().toLowerCase(Locale.ROOT).contains(query))
                .toList();
    }

    private boolean listing() {
        return !search.getText().isEmpty() || tab < FRIENDS;
    }

    @Override
    public void render(DrawContext c, int mouseX, int mouseY, float delta) {
        renderBackground(c, mouseX, mouseY, delta);
        show();
        int accent = Config.accent();
        double seconds = Util.getMeasuringTimeMs() / 1000.0;
        for (int i = 0; i < 80; i++) {
            float px = (float) Math.floorMod((long) (i * 97.3 + Math.sin(seconds * 0.6 + i) * 14), (long) Math.max(1, width));
            float py = height - (float) ((seconds * (6 + i % 7 * 3) + i * 53) % (height + 10));
            float size = 1.5f + i % 3;
            Draw.round(c, px, py, size, size, size / 2, (accent & 0xFFFFFF) | 0x66000000);
        }

        int style = (int) Config.num("menuAnim", 0);
        float t = Anim.ease(opened, style >= 3 ? 650 : 280);
        c.getMatrices().push();
        if (t < 1f) intro(c, style, t);
        // Styles that build the panel show it only once the pieces have arrived
        if (!(t < 0.7f && (style == 3 || style == 6)) && !(t < 0.3f && style == 4)) panel(c, mouseX, mouseY, delta);
        c.getMatrices().pop();
        Popup.render(c);
    }

    private void intro(DrawContext c, int style, float t) {
        int x = left();
        int y = top();
        int accent = Config.accent() & 0xFFFFFF;
        float cx = width / 2f;
        float cy = height / 2f;
        Random random = new Random(3);
        if (style == 0) {
            scale(c, 0.8f + 0.2f * t);
        } else if (style == 1) {
            c.getMatrices().translate(-(1 - t) * (x + W), 0f, 0f);
        } else if (style == 2) {
            c.getMatrices().translate(0f, (1 - t) * (height - y), 0f);
        } else if (style == 3 && t < 0.7f) {
            float p = t / 0.7f;
            for (int i = 0; i < 70; i++) {
                float tx = x + i % 10 * 42;
                float ty = y + i / 10 * 35.2f;
                float away = (1 - p) * (1 - p);
                float fx = tx + (random.nextFloat() - 0.5f) * width * 1.6f * away;
                float fy = ty + (random.nextFloat() - 0.5f) * height * 1.6f * away;
                Draw.round(c, fx, fy, 41, 34, 5, 0xEE0E0D1A);
                Draw.round(c, fx, fy, 41, 2, 1, ((int) ((1 - p) * 255) << 24) | accent);
            }
        } else if (style == 4) {
            if (t < 0.65f) {
                for (int bolt = 0; bolt < 4; bolt++) {
                    float px = x + bolt * W / 3f;
                    for (int py = 0; py < y + H; py += 5) {
                        px += (random.nextInt(11) - 5) + (float) Math.sin(t * 60 + py);
                        c.fill((int) px - 3, py, (int) px + 4, py + 5, 0x44000000 | accent);
                        c.fill((int) px, py, (int) px + 2, py + 5, 0xFFFFFFFF);
                    }
                }
                if (t > 0.3f) c.fill(0, 0, width, height, ((int) ((0.65f - t) * 300) << 24) | accent);
            }
        } else if (style == 5) {
            c.getMatrices().translate(cx, cy, 0f);
            c.getMatrices().multiply(RotationAxis.POSITIVE_Z.rotationDegrees((1 - t) * -200));
            c.getMatrices().scale(Math.max(0.02f, t), Math.max(0.02f, t), 1f);
            c.getMatrices().translate(-cx, -cy, 0f);
            for (int i = 0; i < 90; i++) {
                double angle = i * 0.7 + (1 - t) * 6;
                float radius = (1 - t) * 260 * (0.4f + random.nextFloat());
                Draw.round(c, cx + (float) Math.cos(angle) * radius, cy + (float) Math.sin(angle) * radius, 3, 3, 1.5f, 0xFF000000 | accent);
            }
        } else if (style == 6) {
            if (t < 0.7f) {
                float p = t / 0.7f;
                for (int i = 0; i < 260; i++) {
                    float tx = x + random.nextFloat() * W;
                    float ty = y + random.nextFloat() * H;
                    double angle = random.nextFloat() * Math.PI * 2 + (1 - p) * 3;
                    float radius = (1 - p) * 300;
                    float size = 2 + random.nextFloat() * 4;
                    Draw.round(c, tx + (float) Math.cos(angle) * radius, ty + (float) Math.sin(angle) * radius,
                            size, size, size / 2, ((int) (p * 230) << 24) | (i % 3 == 0 ? 0xFFFFFF : accent));
                }
            } else {
                scale(c, 0.94f + 0.06f * (t - 0.7f) / 0.3f);
            }
        } else if (style == 7) {
            float shake = (1 - t) * 60;
            Random now = new Random(Util.getMeasuringTimeMs() / 40);
            for (int i = 0; i < 14; i++) {
                float by = y + now.nextInt(H);
                Draw.round(c, x + (now.nextFloat() - 0.5f) * shake * 4, by, W * now.nextFloat(), 3, 1,
                        ((int) ((1 - t) * 200) << 24) | (i % 2 == 0 ? accent : 0x33E0FF));
            }
            c.getMatrices().translate((now.nextFloat() - 0.5f) * shake, 0f, 0f);
        }
    }

    private void scale(DrawContext c, float k) {
        c.getMatrices().translate(width / 2f * (1 - k), height / 2f * (1 - k), 0f);
        c.getMatrices().scale(k, k, 1f);
    }

    private void panel(DrawContext c, int mouseX, int mouseY, float delta) {
        int x = left();
        int y = top();
        int accent = Config.accent();
        Draw.round(c, x, y, W, H, 12, 0xF20E0D1A);
        Draw.round(c, x, y, 44, H, 12, 0x2A000000);
        Images.logo(c, x + 10, y + 8, 24, 1f);
        Draw.text(c, "Astrix", x + 54, y + 10, Draw.WHITE);
        Draw.text(c, !search.getText().isEmpty() ? "Поиск" : tab == SETTINGS ? "Настройки" : TABS[tab], x + 54, y + 22, accent);

        String name = client.getSession().getUsername();
        Images.avatar(c, x + W - 34, y + 8, 24);
        Draw.text(c, name, x + W - 40 - Draw.width(name), y + 11, Draw.WHITE);
        Draw.text(c, "ID: " + name, x + W - 40 - Draw.width("ID: " + name), y + 22, Draw.MUTED);

        int hovered = -1;
        for (int i = 0; i < TABS.length; i++) {
            int ty = y + 42 + i * 32;
            if (inside(mouseX, mouseY, x + 9, ty, 26, 26)) hovered = i;
            if (i == tab || hovered == i) Draw.round(c, x + 9, ty, 26, 26, 8, (accent & 0xFFFFFF) | (i == tab ? 0x66000000 : 0x33000000));
            Images.icon(c, ICONS[i], x + 13, ty + 4, 18, i == tab ? -1 : Draw.MUTED);
        }
        boolean gear = inside(mouseX, mouseY, x + 9, y + H - 34, 26, 26);
        if (gear || tab == SETTINGS) Draw.round(c, x + 9, y + H - 34, 26, 26, 8, (accent & 0xFFFFFF) | 0x44000000);
        Images.icon(c, "settings", x + 13, y + H - 30, 18, tab == SETTINGS || gear ? -1 : Draw.MUTED);

        if (listing()) {
            List<Features.Feature> rows = rows();
            for (int i = 0; i < ROWS && scroll + i < rows.size(); i++) {
                Features.Feature f = rows.get(scroll + i);
                int ry = y + 42 + i * 28;
                boolean on = f.on();
                Draw.round(c, x + 54, ry, W - 64, 24, 7, inside(mouseX, mouseY, x + 54, ry, W - 64, 24) ? 0x26FFFFFF : 0x14FFFFFF);
                if (on) Draw.round(c, x + 57, ry + 6, 2.5f, 12, 1, accent);
                Draw.text(c, f.name(), x + 66, ry + 8, on ? Draw.WHITE : Draw.MUTED);
                if (f.styles().length > 0) {
                    String style = f.styles()[Features.style(f.key()) % f.styles().length];
                    Draw.text(c, style, x + W - 60 - Draw.width(style), ry + 8, accent);
                }
                Draw.round(c, x + W - 46, ry + 6, 28, 12, 6, on ? accent : 0xFF3B3853);
                Draw.round(c, x + W - 44 + (on ? 16 : 0), ry + 8, 8, 8, 4, 0xFFFFFFFF);
            }
            if (rows.size() > ROWS) {
                float part = ROWS * 28f * ROWS / rows.size();
                float offset = (ROWS * 28f - part) * scroll / (rows.size() - ROWS);
                Draw.round(c, x + W - 6, y + 42 + offset, 2, part, 1, accent);
            }
            Draw.text(c, "ЛКМ: вкл/выкл   ПКМ: настройки", x + 54, y + H - 12, Draw.MUTED);
        } else if (tab == FRIENDS) {
            Draw.round(c, x + 336, y + 45, 74, 18, 6, accent);
            Draw.text(c, "Добавить", x + 373 - Draw.width("Добавить") / 2, y + 50, 0xFF100C24);
            for (int i = 0; i < Math.min(7, Config.friends.size()); i++) {
                String who = Config.friends.get(i);
                int fy = y + 72 + i * 22;
                boolean online = client.getNetworkHandler() != null && client.getNetworkHandler().getPlayerListEntry(who) != null;
                Draw.round(c, x + 54, fy, W - 64, 19, 6, 0x14FFFFFF);
                Draw.round(c, x + 61, fy + 7, 5, 5, 2.5f, online ? 0xFF4ADE80 : 0xFF6B6785);
                Draw.text(c, who, x + 72, fy + 5, Draw.WHITE);
                Draw.text(c, "Написать", x + W - 82, fy + 5, accent);
                Draw.text(c, "✕", x + W - 24, fy + 5, Draw.MUTED);
            }
        } else {
            Draw.text(c, "Анимация открытия меню", x + 54, y + 46, Draw.MUTED);
            int current = (int) Config.num("menuAnim", 0);
            for (int i = 0; i < ANIMATIONS.length; i++) {
                int bx = x + 54 + i % 3 * 120;
                int by = y + 62 + i / 3 * 28;
                Draw.round(c, bx, by, 114, 22, 7, i == current ? accent : 0x1CFFFFFF);
                Draw.text(c, ANIMATIONS[i], bx + 57 - Draw.width(ANIMATIONS[i]) / 2, by + 7, i == current ? 0xFF100C24 : Draw.WHITE);
            }
            Draw.round(c, x + 54, y + 156, 114, 22, 7, 0x1CFFFFFF);
            Draw.text(c, "Выбрать аватарку", x + 111 - Draw.width("Выбрать аватарку") / 2, y + 163, Draw.WHITE);
        }

        search.render(c, mouseX, mouseY, delta);
        if (friend.visible) friend.render(c, mouseX, mouseY, delta);
        if (hovered >= 0 || gear) {
            String label = gear ? "Настройки" : TABS[hovered];
            int ty = gear ? y + H - 30 : y + 46 + hovered * 32;
            Draw.round(c, x - Draw.width(label) - 14, ty, Draw.width(label) + 12, 18, 6, 0xF6141226);
            Draw.text(c, label, x - Draw.width(label) - 8, ty + 5, Draw.WHITE);
        }
    }

    private void open(int next) {
        tab = next;
        scroll = 0;
        search.setText("");
        show();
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
        for (int i = 0; i < TABS.length; i++) {
            if (inside(mouseX, mouseY, x + 9, y + 42 + i * 32, 26, 26)) {
                open(i);
                return true;
            }
        }
        if (inside(mouseX, mouseY, x + 9, y + H - 34, 26, 26)) {
            open(SETTINGS);
            return true;
        }
        if (listing()) {
            List<Features.Feature> rows = rows();
            for (int i = 0; i < ROWS && scroll + i < rows.size(); i++) {
                if (!inside(mouseX, mouseY, x + 54, y + 42 + i * 28, W - 64, 24)) continue;
                Features.Feature f = rows.get(scroll + i);
                if (button == 1) Popup.open(f, mouseX, mouseY, width, height);
                else f.toggle();
                return true;
            }
        } else if (tab == FRIENDS) {
            if (inside(mouseX, mouseY, x + 336, y + 45, 74, 18)) {
                addFriend();
                return true;
            }
            for (int i = 0; i < Math.min(7, Config.friends.size()); i++) {
                int fy = y + 72 + i * 22;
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
        } else {
            for (int i = 0; i < ANIMATIONS.length; i++) {
                if (inside(mouseX, mouseY, x + 54 + i % 3 * 120, y + 62 + i / 3 * 28, 114, 22)) {
                    Config.set("menuAnim", i);
                    Config.save();
                    opened = Util.getMeasuringTimeMs();
                    return true;
                }
            }
            if (inside(mouseX, mouseY, x + 54, y + 156, 114, 22)) {
                chooseAvatar();
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        if (listing()) scroll = Math.max(0, Math.min(Math.max(0, rows().size() - ROWS), scroll - (int) Math.signum(vertical)));
        return true;
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private void addFriend() {
        String name = friend.getText().trim();
        if (name.matches("[A-Za-z0-9_]{3,16}") && !Config.friends.contains(name)) {
            Config.friends.add(name);
            Config.save();
            friend.setText("");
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
        return super.mouseDragged(mouseX, mouseY, button, deltaX, deltaY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (Popup.release()) return true;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_RIGHT_SHIFT) {
            close();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ENTER && friend.isFocused()) {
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
