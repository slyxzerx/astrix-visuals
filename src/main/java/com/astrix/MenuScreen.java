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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.Random;

public class MenuScreen extends Screen {
    private static final String[] DOCK = {"visuals", "friends", "configs", "settings"};
    private static final int[] DOCK_TABS = {0, 3, 4, 5};
    private static final float[] ACCENT_HUES = {0.0f, 0.16f, 0.36f, 0.54f, 0.75f, 0.70f, 0.85f};
    private static final int W = 440;
    private static final int H = 276;
    private static final String[] TABS = {"Visuals", "HUD", "Utilities", "Friends", "Configs"};
    private static final String[] ICONS = {"visuals", "hud", "utilities", "friends"};
    private static final String[] ANIMATIONS = {"Зум", "Слева", "Снизу", "Сборка из частей", "Молния",
            "Чёрная дыра", "Антиматерия", "Глитч", "Без анимации", "Из атомов"};
    private static final int FRIENDS = 3, CONFIGS = 4, SETTINGS = 5, PROFILE = 6;
    private static final int CELL = 207, HEAD = 29, LIST_TOP = 42, LIST_BOTTOM = 260;
    private static final long started = System.currentTimeMillis();
    private String note = "";
    private static int tab = 0;
    private float scroll, scrollTarget;
    private Features.Feature expanded;
    private Features.Feature binding;
    private final Map<Features.Feature, Float> progress = new HashMap<>();
    private final Map<Features.Feature, Settings> boxes = new HashMap<>();
    private long frame = Util.getMeasuringTimeMs();
    private TextFieldWidget search;
    private TextFieldWidget friend;
    private TextFieldWidget config;
    private long opened = Util.getMeasuringTimeMs();

    public MenuScreen() {
        super(Text.literal("Astrix"));
    }

    private int left() {
        return (width - W) / 2;
    }

    private static final float[] SIZES = {1f, 0.95f, 0.9f};
    private static final String[] SIZE_NAMES = {"100%", "95%", "90%"};

    private float zoom() {
        // Small windows shrink the panel so the dock under it stays on screen
        return Math.min(SIZES[(int) Config.num("menuSize", 1) % SIZES.length], height / 326f);
    }

    private int originX() {
        return Math.round(width * (1 - zoom()) / 2f);
    }

    private int originY() {
        return Math.round(height * (1 - zoom()) / 2f);
    }

    /** Screen coordinates to the coordinates of the shrunk panel. */
    private double localX(double x) {
        return (x - originX()) / zoom();
    }

    private double localY(double y) {
        return (y - originY()) / zoom();
    }

    /** Scissor for a rectangle given in panel coordinates. */
    private void clip(DrawContext c, int x1, int y1, int x2, int y2) {
        float k = zoom();
        c.getMatrices().push();
        c.getMatrices().loadIdentity();
        c.enableScissor(originX() + Math.round(x1 * k), originY() + Math.round(y1 * k),
                originX() + Math.round(x2 * k), originY() + Math.round(y2 * k));
        c.getMatrices().pop();
    }

    private int top() {
        return (height - H) / 2;
    }

    @Override
    protected void init() {
        search = new TextFieldWidget(textRenderer, left() + 180, top() + 11, 86, 18, Text.literal("Поиск"));
        search.setChangedListener(text -> scrollTarget = 0);
        friend = new TextFieldWidget(textRenderer, left() + 32, top() + 66, 274, 18, Text.literal("Ник друга"));
        friend.setMaxLength(16);
        config = new TextFieldWidget(textRenderer, left() + 32, top() + 66, 274, 18, Text.literal("Имя конфига"));
        config.setMaxLength(24);
        // Selectable only: they are drawn by hand in the client style
        addSelectableChild(search);
        addSelectableChild(friend);
        addSelectableChild(config);
        show();
    }

    private void show() {
        boolean searching = !search.getText().isEmpty();
        friend.visible = tab == FRIENDS && !searching;
        config.visible = tab == CONFIGS && !searching;
    }

    private List<Features.Feature> rows() {
        String query = search.getText().toLowerCase(Locale.ROOT).trim();
        int wanted = tab;
        return Features.ALL.stream()
                .filter(f -> query.isEmpty() ? f.tab() == wanted : f.name().toLowerCase(Locale.ROOT).contains(query))
                .toList();
    }

    private boolean listing() {
        return !search.getText().isEmpty() || tab < FRIENDS;
    }

    private record Cell(Features.Feature feature, int x, int y, int height) {}

    /** Two independent columns, so an opened card only pushes its own column down. */
    private List<Cell> layout() {
        List<Cell> cells = new ArrayList<>();
        int[] bottom = {0, 0};
        List<Features.Feature> rows = rows();
        for (int i = 0; i < rows.size(); i++) {
            Features.Feature f = rows.get(i);
            float open = progress.getOrDefault(f, 0f);
            int height = HEAD + (open > 0 ? Math.round(open * box(f).height()) : 0);
            int column = i % 2;
            cells.add(new Cell(f, left() + 10 + column * (CELL + 6), top() + LIST_TOP + bottom[column] - Math.round(scroll), height));
            bottom[column] += height + 4;
        }
        return cells;
    }

    private Settings box(Features.Feature f) {
        return boxes.computeIfAbsent(f, Settings::new);
    }

    private float maxScroll(List<Cell> cells) {
        int end = 0;
        for (Cell cell : cells) end = Math.max(end, cell.y() + cell.height() + Math.round(scroll) - top() - LIST_TOP);
        return Math.max(0, end - (LIST_BOTTOM - LIST_TOP));
    }

    private void animate() {
        long now = Util.getMeasuringTimeMs();
        float step = 1f - (float) Math.exp(-Math.min(100, now - frame) / 60.0);
        frame = now;
        for (Features.Feature f : Features.ALL) {
            float target = f == expanded ? 1f : 0f;
            float value = progress.getOrDefault(f, 0f);
            if (value == target) continue;
            value += (target - value) * step;
            progress.put(f, Math.abs(target - value) < 0.01f ? target : value);
        }
        scroll += (scrollTarget - scroll) * step;
    }

    @Override
    public void render(DrawContext c, int mouseX, int mouseY, float delta) {
        renderBackground(c, mouseX, mouseY, delta);
        if (!Config.text("menuDim.rgb", "").isEmpty()) c.fill(0, 0, width, height, 0x99000000 | (Config.colorOf("menuDim") & 0xFFFFFF));
        show();
        animate();
        int accent = Config.accent();
        double seconds = Util.getMeasuringTimeMs() / 1000.0;
        for (int i = 0; i < 80; i++) {
            float px = (float) Math.floorMod((long) (i * 97.3 + Math.sin(seconds * 0.6 + i) * 14), (long) Math.max(1, width));
            float py = height - (float) ((seconds * (6 + i % 7 * 3) + i * 53) % (height + 10));
            float size = 1.5f + i % 3;
            Draw.round(c, px, py, size, size, size / 2, (accent & 0xFFFFFF) | 0x66000000);
        }

        int style = (int) Config.num("menuAnim", 9);
        float linear = Math.min(1f, (Util.getMeasuringTimeMs() - opened) / 1100f);
        float t = Anim.ease(opened, style >= 3 ? 650 : 280);
        c.getMatrices().push();
        if (t < 1f) intro(c, style, t);
        // Styles that build the panel show it only once the pieces have arrived
        if (!(t < 0.7f && (style == 3 || style == 6)) && !(t < 0.3f && style == 4) && !(style == 9 && linear < 0.62f)) {
            Draw.begin(c, originX(), originY(), zoom());
            panel(c, (int) localX(mouseX), (int) localY(mouseY), delta);
            Draw.end(c);
        }
        c.getMatrices().pop();
        if (style == 9 && linear < 1f) atoms(c, linear);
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
                float ty = y + i / 10 * 39.5f;
                float away = (1 - p) * (1 - p);
                float fx = tx + (random.nextFloat() - 0.5f) * width * 1.6f * away;
                float fy = ty + (random.nextFloat() - 0.5f) * height * 1.6f * away;
                Draw.round(c, fx, fy, 41, 39, 5, 0xEE0E0D1A);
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

    /** Tiny particles fly in, build the panel and then dissolve. */
    private void atoms(DrawContext c, float p) {
        Random random = new Random(7);
        float in = Math.min(1f, p / 0.65f);
        float eased = 1 - (1 - in) * (1 - in) * (1 - in);
        float gone = Math.max(0, (p - 0.65f) / 0.35f);
        int accent = Config.accent() & 0xFFFFFF;
        float k = zoom();
        int cols = 56, rows = 36;
        for (int i = 0; i < cols * rows; i++) {
            float tx = originX() + (left() + (i % cols + 0.5f) * W / cols) * k;
            float ty = originY() + (top() + (i / cols + 0.5f) * H / rows) * k;
            double angle = random.nextFloat() * Math.PI * 2 + (1 - eased) * 4;
            float radius = (1 - eased) * (80 + random.nextFloat() * width * 0.6f) + gone * random.nextFloat() * 14;
            int x = Math.round(tx + (float) Math.cos(angle) * radius);
            int y = Math.round(ty + (float) Math.sin(angle) * radius);
            int alpha = (int) (235 * Math.min(1f, p * 4) * (1 - gone));
            if (alpha < 8) continue;
            int size = i % 7 == 0 ? 3 : 2;
            c.fill(x, y, x + size, y + size, alpha << 24 | (i % 5 == 0 ? 0xFFFFFF : accent));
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
        Draw.round(c, x, y, W, H, 12, Config.background(0.95f));
        Images.logo(c, x + 8, y + 8, 24, zoom());
        int tx = x + 38;
        for (int i = 0; i < 3; i++) {
            boolean here = tab == i && search.getText().isEmpty();
            Draw.text(c, TABS[i], tx, y + 16, here ? Draw.WHITE : inside(mouseX, mouseY, tx - 4, y + 10, Draw.width(TABS[i]) + 8, 20) ? 0xFFC9C7D8 : 0xFF6F6D86);
            tx += Draw.width(TABS[i]) + 8;
        }

        String name = client.getSession().getUsername();
        Images.avatar(c, x + W - 34, y + 8, 24, zoom());
        int nick = x + W - 40 - Draw.width(name);
        Draw.text(c, name, nick, y + 16, Draw.WHITE);
        Draw.round(c, nick - 30, y + 12, 24, 16, 6, inside(mouseX, mouseY, nick - 30, y + 12, 24, 16) ? 0x44FFFFFF : 0x1CFFFFFF);
        String language = Lang.english() ? "EN" : "RU";
        Draw.text(c, language, nick - 18 - Draw.width(language) / 2, y + 16, Draw.WHITE);
        boolean configs = tab == CONFIGS;
        Draw.round(c, nick - 54, y + 10, 20, 20, 6, configs ? (accent & 0xFFFFFF) | 0x77000000
                : inside(mouseX, mouseY, nick - 54, y + 10, 20, 20) ? 0x44FFFFFF : 0x1CFFFFFF);
        for (int i = 0; i < 3; i++) Draw.round(c, nick - 49, y + 15 + i * 4.3f, 10, 1.5f, 0.7f, Draw.WHITE);
        search.setX(nick - 146);
        search.setY(y + 11);
        // Dock under the panel
        Draw.round(c, x + W / 2 - 80, y + H - 6, 160, 30, 10, Config.background(0.97f));
        int hovered = -1;
        for (int i = 0; i < DOCK.length; i++) {
            int dx = x + W / 2 - 74 + i * 30;
            if (inside(mouseX, mouseY, dx, y + H - 2, 28, 22)) hovered = i;
            boolean here = tab == DOCK_TABS[i];
            if (here || hovered == i) Draw.round(c, dx + 3, y + H - 2, 22, 22, 7, here ? accent : (accent & 0xFFFFFF) | 0x33000000);
            Images.icon(c, DOCK[i], dx + 7, y + H + 2, 14, zoom(), here ? 0xFF10121C : Draw.MUTED);
        }

        field(c, search, "Поиск...");
        boolean shifted = tab >= FRIENDS && search.getText().isEmpty();
        if (shifted) {
            c.getMatrices().push();
            c.getMatrices().translate(-22f, 0f, 0f);
            mouseX += 22;
        }
        if (listing()) {
            list(c, mouseX, mouseY);
        } else if (tab == FRIENDS) {
            c.getMatrices().push();
            c.getMatrices().translate(22f, 0f, 0f);
            field(c, friend, "Ник друга...");
            c.getMatrices().pop();
            button(c, x + 336, y + 66, 94, "Добавить", true);
            for (int i = 0; i < Math.min(7, Config.friends.size()); i++) {
                String who = Config.friends.get(i);
                int fy = y + 90 + i * 22;
                boolean online = client.getNetworkHandler() != null && client.getNetworkHandler().getPlayerListEntry(who) != null;
                Draw.round(c, x + 54, fy, W - 64, 19, 6, 0x14FFFFFF);
                Draw.round(c, x + 61, fy + 7, 5, 5, 2.5f, online ? 0xFF4ADE80 : 0xFF6B6785);
                Draw.text(c, who, x + 72, fy + 5, Draw.WHITE);
                Draw.text(c, "Написать", x + W - 82, fy + 5, accent);
                Draw.text(c, "✕", x + W - 24, fy + 5, Draw.MUTED);
            }
        } else if (tab == CONFIGS) {
            c.getMatrices().push();
            c.getMatrices().translate(22f, 0f, 0f);
            field(c, config, "Имя конфига...");
            c.getMatrices().pop();
            button(c, x + 336, y + 66, 94, "Создать", true);
            List<String> names = Config.profileNames();
            for (int i = 0; i < Math.min(7, names.size()); i++) {
                int fy = y + 90 + i * 22;
                boolean current = names.get(i).equals(Config.text("profile", ""));
                Draw.round(c, x + 54, fy, W - 64, 19, 6, current ? (accent & 0xFFFFFF) | 0x44000000 : 0x14FFFFFF);
                Draw.text(c, names.get(i), x + 62, fy + 5, Draw.WHITE);
                Draw.text(c, "Поделиться", x + W - 160, fy + 5, Draw.WHITE);
                Draw.text(c, "Загрузить", x + W - 84, fy + 5, accent);
                Draw.text(c, "✕", x + W - 24, fy + 5, Draw.MUTED);
            }
            button(c, x + 54, y + 246, 140, "Импорт из буфера", false);
            Draw.text(c, note, x + 202, y + 251, Draw.MUTED);
            if (names.isEmpty()) Draw.text(c, "Введите имя и нажмите «Создать»", x + 54, y + 92, Draw.MUTED);
        } else if (tab == PROFILE) {
            Draw.round(c, x + 54, y + 64, W - 64, 82, 10, 0x14FFFFFF);
            Images.avatar(c, x + 66, y + 73, 64, zoom());
            Draw.text(c, name, x + 142, y + 80, Draw.WHITE);
            Draw.text(c, "Ник: " + name, x + 142, y + 94, Draw.MUTED);
            Draw.text(c, "Конфиг: " + Config.text("profile", "не выбран"), x + 142, y + 108, accent);
            stat(c, x + 54, y + 154, "Удары", String.valueOf(Combat.hits));
            stat(c, x + 181, y + 154, "Друзья", String.valueOf(Config.friends.size()));
            stat(c, x + 308, y + 154, "В игре", (System.currentTimeMillis() - started) / 60000 + " мин");
            button(c, x + 54, y + 206, 140, "Выбрать аватарку", true);
            button(c, x + W - 92, y + 206, 82, "Закрыть", false);
            Draw.round(c, x + 202, y + 200, 140, 32, 8, 0x14FFFFFF);
            Draw.text(c, "Astrix Lifetime", x + 208, y + 204, Draw.WHITE);
            Draw.text(c, "∞", x + 332, y + 204, Draw.MUTED);
            Draw.round(c, x + 208, y + 220, 100, 3, 1.5f, accent);
            Draw.text(c, "100%", x + 312, y + 216, accent);
        } else if (colors) {
            chip(c, x + 120, y + 42, "Назад", false, 78);
            colorPage(c, x, y);
        } else {
            chip(c, x + 120, y + 42, "Цвета меню", false, 78);
            for (int i = 0; i < ACCENT_HUES.length; i++) {
                Draw.round(c, x + 209 + i * 15, y + 45, 9, 9, 4.5f, java.awt.Color.HSBtoRGB(ACCENT_HUES[i], 0.52f, 1f) | 0xFF000000);
            }
            card(c, x + 54, y + 62, W - 64, 108, "Анимация открытия");
            for (int i = 0; i < SIZES.length; i++) {
                chip(c, x + W - 124 + i * 37, y + 64, SIZE_NAMES[i], (int) Config.num("menuSize", 1) == i, 34);
            }
            int current = (int) Config.num("menuAnim", 9);
            for (int i = 0; i < ANIMATIONS.length; i++) {
                int bx = x + 62 + i % 3 * 122;
                int by = y + 82 + i / 3 * 22;
                Draw.round(c, bx, by, 116, 19, 8, i == current ? accent : inside(mouseX, mouseY, bx, by, 116, 19) ? 0x33FFFFFF : 0x1CFFFFFF);
                Draw.text(c, ANIMATIONS[i], bx + 58 - Draw.width(ANIMATIONS[i]) / 2, by + 5, i == current ? 0xFF100C24 : Draw.WHITE);
            }
            float round = Config.num("round", 0.5f);
            card(c, x + 54, y + 176, W - 64, 30, "Общее скругление");
            Draw.round(c, x + 190, y + 189, 224, 4, 2, 0xFF3B3853);
            Draw.round(c, x + 190, y + 189, 224 * round, 4, 2, (accent & 0xFFFFFF) | 0x88000000);
            Draw.round(c, x + 190 + 224 * round - 4, y + 187, 8, 8, 4, accent);
            card(c, x + 54, y + 212, W - 64, 46, "Угол кнопки сетки");
            String[] corners = {"Слева сверху", "Справа сверху", "Справа снизу", "Слева снизу"};
            int corner = (int) Config.num("gridCorner", 0) % 4;
            for (int i = 0; i < 4; i++) chip(c, x + 62 + i * 91, y + 234, corners[i], corner == i, 87);
        }

        if (shifted) c.getMatrices().pop();
        Draw.text(c, "by: slyxzerx", x + W - 10 - Draw.width("by: slyxzerx"), y + H - 12, Config.accent());
        if (hovered >= 0) {
            String label = hovered == 3 ? "Настройки" : TABS[DOCK_TABS[hovered]];
            int dx = x + W / 2 - 60 + hovered * 30 - Draw.width(label) / 2;
            Draw.round(c, dx - 6, y + H - 22, Draw.width(label) + 12, 15, 6, 0xF6141226);
            Draw.text(c, label, dx, y + H - 19, Draw.WHITE);
        }
    }

    private static void chip(DrawContext c, int x, int y, String label, boolean selected) {
        chip(c, x, y, label, selected, 80);
    }

    private static void chip(DrawContext c, int x, int y, String label, boolean selected, int w) {
        Draw.round(c, x, y, w, 16, 8, selected ? Config.accent() : 0x1CFFFFFF);
        Draw.text(c, label, x + w / 2 - Draw.width(label) / 2, y + 4, selected ? 0xFF100C24 : Draw.WHITE);
    }

    private static void card(DrawContext c, int x, int y, int w, int h, String title) {
        Draw.round(c, x, y, w, h, 10, 0x10FFFFFF);
        Draw.text(c, title, x + 8, y + (h == 30 ? 11 : 6), Draw.MUTED);
    }

    /** Text box in the client style; the vanilla widget only handles the typing. */
    private static void field(DrawContext c, TextFieldWidget input, String placeholder) {
        int x = input.getX(), y = input.getY(), w = input.getWidth();
        boolean focused = input.isFocused();
        Draw.round(c, x, y, w, 18, 9, focused ? (Config.accent() & 0xFFFFFF) | 0x55000000 : 0x1CFFFFFF);
        Draw.round(c, x + 1, y + 1, w - 2, 16, 8, Config.background(0.95f));
        String text = input.getText();
        String before = text.substring(0, Math.min(input.getCursor(), text.length()));
        while (Draw.width(before) > w - 20) before = before.substring(1);
        String shown = text.isEmpty() ? placeholder : before + text.substring(Math.min(input.getCursor(), text.length()));
        while (shown.length() > 1 && Draw.width(shown) > w - 18) shown = shown.substring(0, shown.length() - 1);
        Draw.text(c, shown, x + 9, y + 5, text.isEmpty() ? Draw.MUTED : Draw.WHITE);
        if (focused && System.currentTimeMillis() / 500 % 2 == 0) {
            Draw.round(c, x + 9 + Draw.width(before), y + 4, 1, 10, 0, Config.accent());
        }
    }

    private void list(DrawContext c, int mouseX, int mouseY) {
        int x = left();
        int y = top();
        int accent = Config.accent();
        List<Cell> cells = layout();
        scrollTarget = Math.min(scrollTarget, maxScroll(cells));
        clip(c, x + 8, y + LIST_TOP, x + W - 8, y + LIST_BOTTOM);
        for (Cell cell : cells) {
            if (cell.y() > y + LIST_BOTTOM || cell.y() + cell.height() < y + LIST_TOP) continue;
            Features.Feature f = cell.feature();
            int cx = cell.x(), cy = cell.y();
            boolean on = f.on();
            boolean hover = inside(mouseX, mouseY, cx, cy, CELL, HEAD);
            Draw.round(c, cx, cy, CELL, cell.height(), 8, on ? (hover ? 0x20FFFFFF : 0x16FFFFFF) : (hover ? 0x12FFFFFF : 0x08FFFFFF));
            boolean styled = f.styles().length > 0;
            String bind = Binds.name(f);
            String under = f == binding ? "нажмите клавишу (Del)" : styled ? f.styles()[Features.style(f.key()) % f.styles().length] : "";
            if (!bind.isEmpty() && f != binding) under += (under.isEmpty() ? "" : "  ") + "[" + bind + "]";
            Draw.text(c, Draw.fit(f.name(), CELL - 88), cx + 11, cy + (under.isEmpty() ? 10 : 5), on ? Draw.WHITE : Draw.MUTED);
            if (!under.isEmpty()) Draw.text(c, Draw.fit(under, CELL - 88), cx + 11, cy + 17, accent);
            boolean dots = inside(mouseX, mouseY, cx + CELL - 74, cy + 6, 17, 17);
            if (dots || f == binding) Draw.round(c, cx + CELL - 74, cy + 6, 17, 17, 6, (accent & 0xFFFFFF) | 0x44000000);
            for (int d = 0; d < 3; d++) Draw.round(c, cx + CELL - 70 + d * 4, cy + 13.5f, 2, 2, 1, dots ? Draw.WHITE : Draw.MUTED);
            boolean gear = inside(mouseX, mouseY, cx + CELL - 56, cy + 6, 17, 17);
            if (gear || f == expanded) Draw.round(c, cx + CELL - 56, cy + 6, 17, 17, 6, (accent & 0xFFFFFF) | 0x44000000);
            Images.icon(c, "settings", cx + CELL - 53, cy + 9, 11, zoom(), gear || f == expanded ? -1 : Draw.MUTED);
            if (Features.children(f.key()) == null) {
                Draw.round(c, cx + CELL - 34, cy + 9, 26, 11, 5.5f, on ? accent : 0xFF3B3853);
                Draw.round(c, cx + CELL - 32 + (on ? 15 : 0), cy + 11, 7, 7, 3.5f, on ? 0xFF12141F : 0xFF77758C);
            }
            if (cell.height() > HEAD) {
                clip(c, cx, cy + HEAD, cx + CELL, cy + cell.height());
                Draw.round(c, cx + 8, cy + HEAD - 1, CELL - 16, 1, 0, 0x22FFFFFF);
                box(f).render(c, cx, cy + HEAD, CELL);
                c.disableScissor();
            }
        }
        c.disableScissor();
        float max = maxScroll(cells);
        if (max > 0) {
            float space = LIST_BOTTOM - LIST_TOP;
            float part = space * space / (space + max);
            Draw.round(c, x + W - 5, y + LIST_TOP + (space - part) * Math.min(1, scroll / max), 2, part, 1, accent);
        }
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
        Config.set("round", (float) Math.max(0, Math.min(1, (mouseX - left() - 190) / 224)));
    }

    private boolean sliding;
    /** The colour page inside the settings tab, and what is being painted on it. */
    private boolean colors;
    private int part, picker = -1;
    private float hue, sat, val = 1f;
    private static final String[] PARTS = {"Панель", "Левая полоса", "Фон экрана", "Акцент"};
    private static final String[] ENTRIES = {"menu.bg", "menuSide.rgb", "menuDim.rgb", "menu.rgb"};

    private int partColor() {
        if (part == 0) return Config.backOf("menu");
        if (part == 3) return Config.colorOf("menu");
        String key = part == 1 ? "menuSide" : "menuDim";
        return Config.text(key + ".rgb", "").isEmpty() ? 0xFF000000 : Config.colorOf(key);
    }

    private void choose(int next) {
        part = next;
        int rgb = partColor();
        float[] hsb = java.awt.Color.RGBtoHSB(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, null);
        hue = hsb[0];
        sat = hsb[1];
        val = hsb[2];
    }

    private void colorPage(DrawContext c, int x, int y) {
        for (int i = 0; i < PARTS.length; i++) chip(c, x + 54 + i * 95, y + 66, PARTS[i], part == i, 91);
        Settings.palette(c, x + 62, y + 100, W - 80, hue, sat, val);
        button(c, x + 54, y + 200, 140, "Сбросить цвета", false);
    }

    private void paint(double mouseX, double mouseY) {
        float across = (float) Math.max(0, Math.min(1, (mouseX - left() - 62) / (W - 80)));
        if (picker == 1) hue = across;
        else {
            sat = across;
            val = 1 - (float) Math.max(0, Math.min(1, (mouseY - top() - 112) / 48));
        }
        Config.setColor(ENTRIES[part], java.awt.Color.HSBtoRGB(hue, sat, val));
    }

    private void clickColors(double mouseX, double mouseY) {
        int x = left(), y = top();
        for (int i = 0; i < PARTS.length; i++) {
            if (inside(mouseX, mouseY, x + 54 + i * 95, y + 66, 91, 16)) choose(i);
        }
        if (inside(mouseX, mouseY, x + 62, y + 96, W - 80, 14)) {
            int n = (int) ((mouseX - x - 62) / ((W - 80) / (double) Settings.PRESETS.length));
            if (n >= 0 && n < Settings.PRESETS.length) {
                Config.setColor(ENTRIES[part], Settings.PRESETS[n]);
                choose(part);
                Config.save();
            }
        }
        if (inside(mouseX, mouseY, x + 62, y + 112, W - 80, 48)) picker = 0;
        else if (inside(mouseX, mouseY, x + 62, y + 164, W - 80, 14)) picker = 1;
        if (picker >= 0) paint(mouseX, mouseY);
        if (inside(mouseX, mouseY, x + 54, y + 200, 140, 18)) {
            for (String entry : ENTRIES) Config.setText(entry, "");
            choose(part);
            Config.save();
        }
    }


    private void open(int next) {
        tab = next;
        scroll = 0;
        scrollTarget = 0;
        expanded = null;
        binding = null;
        progress.clear();
        search.setText("");
        show();
    }

    @Override
    public boolean mouseClicked(double screenX, double screenY, int button) {
        double mouseX = localX(screenX), mouseY = localY(screenY);
        int x = left();
        int y = top();
        int nick = x + W - 40 - Draw.width(client.getSession().getUsername());
        if (inside(mouseX, mouseY, nick - 30, y + 12, 24, 16)) {
            Lang.toggle();
            return true;
        }
        if (inside(mouseX, mouseY, nick - 54, y + 10, 20, 20)) {
            open(CONFIGS);
            return true;
        }
        if (inside(mouseX, mouseY, nick, y + 6, x + W - 8 - nick, 30)) {
            open(PROFILE);
            return true;
        }
        int tx = x + 38;
        for (int i = 0; i < 3; i++) {
            if (inside(mouseX, mouseY, tx - 4, y + 10, Draw.width(TABS[i]) + 8, 20)) {
                open(i);
                return true;
            }
            tx += Draw.width(TABS[i]) + 8;
        }
        for (int i = 0; i < DOCK.length; i++) {
            if (inside(mouseX, mouseY, x + W / 2 - 74 + i * 30, y + H - 2, 28, 22)) {
                open(DOCK_TABS[i]);
                return true;
            }
        }
        if (tab >= FRIENDS && search.getText().isEmpty()) mouseX += 22;
        if (tab == SETTINGS && !colors) {
            for (int i = 0; i < ACCENT_HUES.length; i++) {
                if (inside(mouseX, mouseY, x + 208 + i * 15, y + 44, 12, 12)) {
                    Config.setColor("menu.rgb", java.awt.Color.HSBtoRGB(ACCENT_HUES[i], 0.52f, 1f));
                    Config.save();
                    return true;
                }
            }
        }
        if (tab == PROFILE && inside(mouseX, mouseY, x + W - 92, y + 206, 82, 18)) {
            close();
            return true;
        }
        if (listing()) {
            if (mouseY >= y + LIST_TOP && mouseY < y + LIST_BOTTOM) {
                for (Cell cell : layout()) {
                    if (!inside(mouseX, mouseY, cell.x(), cell.y(), CELL, cell.height())) continue;
                    Features.Feature f = cell.feature();
                    if (mouseY >= cell.y() + HEAD) {
                        box(f).click(mouseX, mouseY, button);
                    } else if (button == 0 && inside(mouseX, mouseY, cell.x() + CELL - 74, cell.y() + 6, 17, 17)) {
                        binding = binding == f ? null : f;
                    } else if (button == 1 || Features.children(f.key()) != null || inside(mouseX, mouseY, cell.x() + CELL - 56, cell.y() + 6, 17, 17)) {
                        expanded = expanded == f ? null : f;
                    } else if (button == 0) {
                        f.toggle();
                    }
                    return true;
                }
            }
        } else if (tab == FRIENDS) {
            if (inside(mouseX, mouseY, x + 336, y + 66, 94, 18)) {
                addFriend();
                return true;
            }
            for (int i = 0; i < Math.min(7, Config.friends.size()); i++) {
                int fy = y + 90 + i * 22;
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
            if (inside(mouseX, mouseY, x + 54, y + 246, 140, 18)) {
                String added = Config.importProfile(client.keyboard.getClipboard(), config.getText().trim());
                note = added == null ? "В буфере нет кода конфига" : "Добавлен: " + added;
                return true;
            }
            if (inside(mouseX, mouseY, x + 336, y + 66, 94, 18)) {
                String wanted = config.getText().trim();
                if (wanted.isEmpty()) {
                    int n = 1;
                    while (Config.profileNames().contains("Config " + n)) n++;
                    wanted = "Config " + n;
                }
                if (wanted.matches("[\\p{L}\\p{N}_ -]{1,24}")) {
                    Config.saveProfile(wanted);
                    config.setText("");
                }
                return true;
            }
            List<String> names = Config.profileNames();
            for (int i = 0; i < Math.min(7, names.size()); i++) {
                int fy = y + 90 + i * 22;
                if (inside(mouseX, mouseY, x + W - 166, fy, 70, 19)) {
                    String code = Config.export(names.get(i));
                    if (!code.isEmpty()) client.keyboard.setClipboard(code);
                    note = code.isEmpty() ? "Не получилось" : "Код скопирован, отправьте другу";
                    return true;
                }
                if (inside(mouseX, mouseY, x + W - 90, fy, 60, 19)) {
                    Config.loadProfile(names.get(i));
                    return true;
                }
                if (inside(mouseX, mouseY, x + W - 28, fy, 16, 19)) {
                    Config.deleteProfile(names.get(i));
                    return true;
                }
            }
        } else if (tab == PROFILE) {
            if (inside(mouseX, mouseY, x + 54, y + 206, 140, 18) || inside(mouseX, mouseY, x + 66, y + 73, 64, 64)) {
                chooseAvatar();
                return true;
            }
        } else if (inside(mouseX, mouseY, x + 120, y + 42, 78, 16)) {
            colors = !colors;
            if (colors) choose(part);
            return true;
        } else if (colors) {
            clickColors(mouseX, mouseY);
        } else {
            for (int i = 0; i < SIZES.length; i++) {
                if (inside(mouseX, mouseY, x + W - 124 + i * 37, y + 64, 34, 16)) {
                    Config.set("menuSize", i);
                    Config.save();
                    return true;
                }
            }
            for (int i = 0; i < ANIMATIONS.length; i++) {
                if (inside(mouseX, mouseY, x + 62 + i % 3 * 122, y + 82 + i / 3 * 22, 116, 19)) {
                    Config.set("menuAnim", i);
                    Config.save();
                    opened = Util.getMeasuringTimeMs();
                    return true;
                }
            }
            if (inside(mouseX, mouseY, x + 186, y + 183, 232, 16)) {
                sliding = true;
                roundness(mouseX);
                return true;
            }
            for (int i = 0; i < 4; i++) {
                if (inside(mouseX, mouseY, x + 62 + i * 91, y + 234, 87, 16)) {
                    Config.set("gridCorner", i);
                    Config.save();
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX - (tab >= FRIENDS && search.getText().isEmpty() ? 22 : 0), mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double screenX, double screenY, double horizontal, double vertical) {
        if (listing()) scrollTarget = (float) Math.max(0, Math.min(maxScroll(layout()), scrollTarget - vertical * 33));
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
    public boolean mouseDragged(double screenX, double screenY, int button, double deltaX, double deltaY) {
        double mouseX = localX(screenX) + (tab >= FRIENDS && search.getText().isEmpty() ? 22 : 0), mouseY = localY(screenY);
        if (expanded != null) box(expanded).drag(mouseX, mouseY);
        if (sliding) roundness(mouseX);
        if (picker >= 0) paint(mouseX, mouseY);
        return super.mouseDragged(mouseX, mouseY, button, deltaX / zoom(), deltaY / zoom());
    }

    @Override
    public boolean mouseReleased(double screenX, double screenY, int button) {
        double mouseX = localX(screenX), mouseY = localY(screenY);
        if (picker >= 0) {
            picker = -1;
            Config.save();
        }
        if (sliding) {
            sliding = false;
            Config.save();
        }
        if (expanded != null && box(expanded).release()) return true;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (binding != null) {
            boolean clear = keyCode == GLFW.GLFW_KEY_ESCAPE || keyCode == GLFW.GLFW_KEY_DELETE || keyCode == GLFW.GLFW_KEY_BACKSPACE;
            Binds.set(binding, clear ? -1 : keyCode);
            binding = null;
            return true;
        }
        if (expanded != null && box(expanded).key(keyCode)) return true;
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
        Config.save();
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
