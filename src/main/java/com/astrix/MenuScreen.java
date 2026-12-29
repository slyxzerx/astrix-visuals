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
    private static final int W = 440;
    private static final int H = 246;
    private static final String[] TABS = {"Visuals", "HUD", "Utilities", "Friends", "Configs"};
    private static final String[] ICONS = {"visuals", "hud", "utilities", "friends", "configs"};
    private static final String[] ANIMATIONS = {"Зум", "Слева", "Снизу", "Сборка из частей", "Молния",
            "Чёрная дыра", "Антиматерия", "Глитч", "Без анимации"};
    private static final int FRIENDS = 3, CONFIGS = 4, SETTINGS = 5, PROFILE = 6;
    private static final int CELL = 187, STEP = 33;
    private static final long started = System.currentTimeMillis();
    private static boolean animations;
    private static int tab = 0;
    private int scroll = 0;
    private TextFieldWidget search;
    private TextFieldWidget friend;
    private TextFieldWidget creator;
    private TextFieldWidget config;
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
        creator = new TextFieldWidget(textRenderer, left() + 150, top() + 166, 270, 16, Text.literal("Подпись"));
        creator.setMaxLength(48);
        creator.setText(Config.text("creator", "Creator: slyxzerx"));
        creator.setChangedListener(text -> Config.setText("creator", text));
        config = new TextFieldWidget(textRenderer, left() + 56, top() + 46, 270, 16, Text.literal("Имя конфига"));
        config.setMaxLength(24);
        config.setPlaceholder(Text.literal("Имя конфига..."));
        addDrawableChild(creator);
        addDrawableChild(config);
        show();
    }

    private void show() {
        boolean searching = !search.getText().isEmpty();
        friend.visible = tab == FRIENDS && !searching;
        creator.visible = tab == SETTINGS && !searching;
        config.visible = tab == CONFIGS && !searching;
    }

    private List<Features.Feature> rows() {
        String query = search.getText().toLowerCase(Locale.ROOT).trim();
        int wanted = tab == 0 && animations ? Features.ANIMATIONS : tab;
        return Features.ALL.stream()
                .filter(f -> query.isEmpty() ? f.tab() == wanted : f.name().toLowerCase(Locale.ROOT).contains(query))
                .toList();
    }

    private boolean listing() {
        return !search.getText().isEmpty() || tab < FRIENDS;
    }

    /** Visuals has a second row of buttons, so its grid starts lower. */
    private boolean chips() {
        return tab == 0 && search.getText().isEmpty();
    }

    private int gridTop() {
        return top() + (chips() ? 62 : 42);
    }

    private int lines() {
        return chips() ? 5 : 6;
    }

    private int cellX(int i) {
        return left() + 54 + i % 2 * (CELL + 6);
    }

    private int cellY(int i) {
        return gridTop() + i / 2 * STEP;
    }

    private int maxScroll() {
        return Math.max(0, (rows().size() + 1) / 2 - lines());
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
        Hud.creator(c);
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
        c.getMatrices().push();
        c.getMatrices().translate(x, y, 0f);
        Draw.shadow(c, W, H, 12, 0.6f, 18f);
        c.getMatrices().pop();
        Draw.round(c, x, y, W, H, 12, 0xF20E0D1A);
        Draw.round(c, x, y, 44, H, 12, 0x2A000000);
        Images.logo(c, x + 10, y + 8, 24, 1f);
        Draw.text(c, "Astrix", x + 54, y + 10, Draw.WHITE);
        String title = !search.getText().isEmpty() ? "Поиск" : tab == SETTINGS ? "Настройки" : tab == PROFILE ? "Профиль" : TABS[tab];
        Draw.text(c, title, x + 54, y + 22, accent);

        String name = client.getSession().getUsername();
        Images.avatar(c, x + W - 34, y + 8, 24);
        Draw.text(c, name, x + W - 40 - Draw.width(name), y + 11, Draw.WHITE);
        Draw.text(c, "ID: " + name, x + W - 40 - Draw.width("ID: " + name), y + 22, Draw.MUTED);

        int hovered = -1;
        for (int i = 0; i < TABS.length; i++) {
            int ty = y + 40 + i * 30;
            if (inside(mouseX, mouseY, x + 9, ty, 26, 26)) hovered = i;
            if (i == tab || hovered == i) Draw.round(c, x + 9, ty, 26, 26, 8, (accent & 0xFFFFFF) | (i == tab ? 0x66000000 : 0x33000000));
            Images.icon(c, ICONS[i], x + 13, ty + 4, 18, i == tab ? -1 : Draw.MUTED);
        }
        boolean gear = inside(mouseX, mouseY, x + 9, y + H - 34, 26, 26);
        if (gear || tab == SETTINGS) Draw.round(c, x + 9, y + H - 34, 26, 26, 8, (accent & 0xFFFFFF) | 0x44000000);
        Images.icon(c, "settings", x + 13, y + H - 30, 18, tab == SETTINGS || gear ? -1 : Draw.MUTED);

        if (listing()) {
            if (chips()) {
                chip(c, x + 54, y + 41, "Функции", !animations);
                chip(c, x + 140, y + 41, "Animations", animations);
            }
            List<Features.Feature> rows = rows();
            for (int i = 0; i < lines() * 2 && scroll * 2 + i < rows.size(); i++) {
                Features.Feature f = rows.get(scroll * 2 + i);
                int cx = cellX(i), cy = cellY(i);
                boolean on = f.on();
                Draw.round(c, cx, cy, CELL, 29, 8, inside(mouseX, mouseY, cx, cy, CELL, 29) ? 0x26FFFFFF : 0x14FFFFFF);
                if (on) Draw.round(c, cx + 3, cy + 8, 2.5f, 13, 1, accent);
                boolean styled = f.styles().length > 0;
                Draw.text(c, Draw.fit(f.name(), CELL - 48), cx + 11, cy + (styled ? 5 : 10), on ? Draw.WHITE : Draw.MUTED);
                if (styled) Draw.text(c, f.styles()[Features.style(f.key()) % f.styles().length], cx + 11, cy + 17, accent);
                Draw.round(c, cx + CELL - 34, cy + 9, 26, 11, 5.5f, on ? accent : 0xFF3B3853);
                Draw.round(c, cx + CELL - 32 + (on ? 15 : 0), cy + 11, 7, 7, 3.5f, 0xFFFFFFFF);
            }
            if (maxScroll() > 0) {
                float space = lines() * STEP;
                float part = space * lines() / (lines() + maxScroll());
                Draw.round(c, x + W - 5, gridTop() + (space - part) * scroll / maxScroll(), 2, part, 1, accent);
            }
            Draw.text(c, "ЛКМ: вкл/выкл   ПКМ: настройки", x + 54, y + H - 12, Draw.MUTED);
        } else if (tab == FRIENDS) {
            button(c, x + 336, y + 45, 74, "Добавить", true);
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
        } else if (tab == CONFIGS) {
            button(c, x + 336, y + 45, 74, "Сохранить", true);
            List<String> names = Config.profileNames();
            for (int i = 0; i < Math.min(7, names.size()); i++) {
                int fy = y + 72 + i * 22;
                boolean current = names.get(i).equals(Config.text("profile", ""));
                Draw.round(c, x + 54, fy, W - 64, 19, 6, current ? (accent & 0xFFFFFF) | 0x44000000 : 0x14FFFFFF);
                Draw.text(c, names.get(i), x + 62, fy + 5, Draw.WHITE);
                Draw.text(c, "Загрузить", x + W - 84, fy + 5, accent);
                Draw.text(c, "✕", x + W - 24, fy + 5, Draw.MUTED);
            }
            if (names.isEmpty()) Draw.text(c, "Введите имя и нажмите «Сохранить»", x + 54, y + 74, Draw.MUTED);
        } else if (tab == PROFILE) {
            Draw.round(c, x + 54, y + 44, W - 64, 82, 10, 0x14FFFFFF);
            Images.avatar(c, x + 66, y + 53, 64);
            Draw.text(c, name, x + 142, y + 60, Draw.WHITE);
            Draw.text(c, "ID для друзей: " + name, x + 142, y + 74, Draw.MUTED);
            Draw.text(c, "Конфиг: " + Config.text("profile", "не выбран"), x + 142, y + 88, accent);
            stat(c, x + 54, y + 134, "Удары", String.valueOf(Combat.hits));
            stat(c, x + 181, y + 134, "Друзья", String.valueOf(Config.friends.size()));
            stat(c, x + 308, y + 134, "В игре", (System.currentTimeMillis() - started) / 60000 + " мин");
            button(c, x + 54, y + 186, 140, "Выбрать аватарку", true);
        } else {
            int current = (int) Config.num("menuAnim", 0);
            for (int i = 0; i < ANIMATIONS.length; i++) {
                int bx = x + 54 + i % 3 * 127;
                int by = y + 42 + i / 3 * 29;
                Draw.round(c, bx, by, 121, 24, 8, i == current ? accent : 0x1CFFFFFF);
                Draw.text(c, ANIMATIONS[i], bx + 60 - Draw.width(ANIMATIONS[i]) / 2, by + 8, i == current ? 0xFF100C24 : Draw.WHITE);
            }
            float round = Config.num("round", 0.5f);
            Draw.text(c, "Скругление углов", x + 54, y + 140, Draw.MUTED);
            Draw.round(c, x + 190, y + 143, 220, 4, 2, 0xFF3B3853);
            Draw.round(c, x + 190 + 220 * round - 4, y + 141, 8, 8, 4, accent);
            Draw.text(c, "Подпись на экране", x + 54, y + 170, Draw.MUTED);
            String[] corners = {"слева сверху", "справа сверху", "справа снизу", "слева снизу"};
            button(c, x + 54, y + 192, 240, "Кнопка сетки: " + corners[(int) Config.num("gridCorner", 0) % 4], false);
        }

        search.render(c, mouseX, mouseY, delta);
        if (friend.visible) friend.render(c, mouseX, mouseY, delta);
        if (creator.visible) creator.render(c, mouseX, mouseY, delta);
        if (config.visible) config.render(c, mouseX, mouseY, delta);
        if (hovered >= 0 || gear) {
            String label = gear ? "Настройки" : TABS[hovered];
            int ty = gear ? y + H - 30 : y + 44 + hovered * 30;
            Draw.round(c, x - Draw.width(label) - 14, ty, Draw.width(label) + 12, 18, 6, 0xF6141226);
            Draw.text(c, label, x - Draw.width(label) - 8, ty + 5, Draw.WHITE);
        }
    }

    private static void chip(DrawContext c, int x, int y, String label, boolean selected) {
        Draw.round(c, x, y, 80, 16, 8, selected ? Config.accent() : 0x1CFFFFFF);
        Draw.text(c, label, x + 40 - Draw.width(label) / 2, y + 4, selected ? 0xFF100C24 : Draw.WHITE);
    }

    private static void button(DrawContext c, int x, int y, int w, String label, boolean strong) {
        Draw.round(c, x, y, w, 18, 6, strong ? Config.accent() : 0x1CFFFFFF);
        Draw.text(c, label, x + w / 2 - Draw.width(label) / 2, y + 5, strong ? 0xFF100C24 : Draw.WHITE);
    }

    private static void stat(DrawContext c, int x, int y, String label, String value) {
        Draw.round(c, x, y, 122, 42, 8, 0x14FFFFFF);
        Draw.text(c, label, x + 10, y + 8, Draw.MUTED);
        Draw.text(c, value, x + 10, y + 24, Config.accent());
    }

    private void roundness(double mouseX) {
        Config.set("round", (float) Math.max(0, Math.min(1, (mouseX - left() - 190) / 220)));
    }

    private boolean sliding;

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
        if (inside(mouseX, mouseY, x + W - 140, y + 6, 134, 30)) {
            open(PROFILE);
            return true;
        }
        for (int i = 0; i < TABS.length; i++) {
            if (inside(mouseX, mouseY, x + 9, y + 40 + i * 30, 26, 26)) {
                open(i);
                return true;
            }
        }
        if (inside(mouseX, mouseY, x + 9, y + H - 34, 26, 26)) {
            open(SETTINGS);
            return true;
        }
        if (listing()) {
            if (chips() && inside(mouseX, mouseY, x + 54, y + 41, 166, 16)) {
                animations = mouseX >= x + 137;
                scroll = 0;
                return true;
            }
            List<Features.Feature> rows = rows();
            for (int i = 0; i < lines() * 2 && scroll * 2 + i < rows.size(); i++) {
                if (!inside(mouseX, mouseY, cellX(i), cellY(i), CELL, 29)) continue;
                Features.Feature f = rows.get(scroll * 2 + i);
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
                if (inside(mouseX, mouseY, x + W - 90, fy, 60, 19)) {
                    client.setScreen(new ChatScreen("/msg " + Config.friends.get(i) + " "));
                    return true;
                }
                if (inside(mouseX, mouseY, x + W - 28, fy, 16, 19)) {
                    Config.friends.remove(i);
                    Config.save();
                    return true;
                }
            }
        } else if (tab == CONFIGS) {
            if (inside(mouseX, mouseY, x + 336, y + 45, 74, 18)) {
                String wanted = config.getText().trim();
                if (wanted.matches("[\\p{L}\\p{N}_ -]{1,24}")) {
                    Config.saveProfile(wanted);
                    config.setText("");
                }
                return true;
            }
            List<String> names = Config.profileNames();
            for (int i = 0; i < Math.min(7, names.size()); i++) {
                int fy = y + 72 + i * 22;
                if (inside(mouseX, mouseY, x + W - 90, fy, 60, 19)) {
                    Config.loadProfile(names.get(i));
                    creator.setText(Config.text("creator", "Creator: slyxzerx"));
                    return true;
                }
                if (inside(mouseX, mouseY, x + W - 28, fy, 16, 19)) {
                    Config.deleteProfile(names.get(i));
                    return true;
                }
            }
        } else if (tab == PROFILE) {
            if (inside(mouseX, mouseY, x + 54, y + 186, 140, 18) || inside(mouseX, mouseY, x + 66, y + 53, 64, 64)) {
                chooseAvatar();
                return true;
            }
        } else {
            for (int i = 0; i < ANIMATIONS.length; i++) {
                if (inside(mouseX, mouseY, x + 54 + i % 3 * 127, y + 42 + i / 3 * 29, 121, 24)) {
                    Config.set("menuAnim", i);
                    Config.save();
                    opened = Util.getMeasuringTimeMs();
                    return true;
                }
            }
            if (inside(mouseX, mouseY, x + 186, y + 137, 228, 16)) {
                sliding = true;
                roundness(mouseX);
                return true;
            }
            if (inside(mouseX, mouseY, x + 54, y + 192, 240, 18)) {
                Config.set("gridCorner", ((int) Config.num("gridCorner", 0) + 1) % 4);
                Config.save();
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        if (listing()) scroll = Math.max(0, Math.min(maxScroll(), scroll - (int) Math.signum(vertical)));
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
        if (sliding) roundness(mouseX);
        return super.mouseDragged(mouseX, mouseY, button, deltaX, deltaY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (sliding) {
            sliding = false;
            Config.save();
        }
        if (Popup.release()) return true;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (Popup.key(keyCode)) return true;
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
