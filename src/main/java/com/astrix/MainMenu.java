package com.astrix;

import net.minecraft.SharedConstants;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/** The title screen: a themed scene, the logo and buttons on the left, the theme switch at the bottom. */
public class MainMenu extends Screen {
    private static final String[] THEMES = {"Зима", "Космос", "Под водой"};
    private static final Identifier[] BACKGROUNDS = {
            Identifier.of("astrix", "textures/ui/menu_winter.png"),
            Identifier.of("astrix", "textures/ui/menu_space.png"),
            Identifier.of("astrix", "textures/ui/menu_underwater.png")};
    private static final String[] LABELS = {"Одиночная игра", "Сетевая игра", "Моды", "Аккаунты", "Настройки", "Выход"};
    private static final String[] ICONS = {"m_play", "m_world", "m_mods", "m_account", "settings", "m_exit"};
    private static final int BUTTON_W = 112, BUTTON_H = 17, STEP = 21;

    private final float[] hover = new float[LABELS.length];
    private String note = "";
    private static long themeChanged;
    private static int previous;

    public MainMenu() {
        super(Text.literal("Astrix Visuals"));
    }

    static int accent() {
        return Config.text("mainBg.rgb", "").isEmpty() ? 0x6C4CE0 : Config.colorOf("mainBg") & 0xFFFFFF;
    }

    private static int theme() {
        return Math.floorMod((int) Config.num("menuTheme", 0), THEMES.length);
    }

    /** Picture that covers the whole window without stretching; a new theme fades in over the old one. */
    static void background(DrawContext c, int width, int height) {
        float fade = Math.min(1f, (System.currentTimeMillis() - themeChanged) / 450f);
        if (fade < 1f) picture(c, BACKGROUNDS[previous], width, height, -1);
        picture(c, BACKGROUNDS[theme()], width, height, (int) (fade * 255) << 24 | 0xFFFFFF);
        if (!Config.text("mainBg.rgb", "").isEmpty()) c.fill(0, 0, width, height, 0x33000000 | accent());
        particles(c, width, height);
    }

    private static void picture(DrawContext c, Identifier id, int width, int height, int color) {
        // A slow drift keeps the scene alive
        float k = Math.max(width / 2560f, height / 1440f) * 1.03f;
        int w = (int) Math.ceil(2560 * k), h = (int) Math.ceil(1440 * k);
        int shift = (int) Math.round(Math.sin(System.currentTimeMillis() / 6000.0) * (w - width) / 2);
        c.drawTexture(RenderLayer::getGuiTextured, id, (width - w) / 2 + shift, (height - h) / 2, 0f, 0f, w, h, 2560, 1440, 2560, 1440, color);
    }

    /** Snow, stars or bubbles, depending on the theme. */
    private static void particles(DrawContext c, int width, int height) {
        int theme = theme();
        double t = System.currentTimeMillis() % 1_000_000 / 1000.0;
        for (int i = 0; i < 90; i++) {
            double x = Math.floorMod(i * 977L, (long) Math.max(1, width));
            double fall = (t * (8 + i % 7 * 3) + i * 53) % (height + 10);
            float size = 1f + i % 3 * 0.6f;
            if (theme == 0) {
                Draw.round(c, (float) (x + Math.sin(t + i) * 8), (float) fall - 5, size, size, size / 2, 0xB0FFFFFF);
            } else if (theme == 1) {
                int alpha = (int) (60 + 150 * Math.abs(Math.sin(t * 1.3 + i)));
                Draw.round(c, (float) x, (float) (i * 37 % Math.max(1, height * 3 / 5)), size * 0.7f, size * 0.7f, size / 3, alpha << 24 | 0xFFFFFF);
            } else {
                Draw.round(c, (float) (x + Math.sin(t * 2 + i) * 4), (float) (height + 5 - fall), size + 0.5f, size + 0.5f, size, 0x55BFEFFF);
            }
        }
    }

    /** Shrinks everything on low windows so the buttons always fit. */
    private float scale() {
        return Math.min(1f, height / 250f);
    }

    private int columnTop() {
        return Math.round((height - (34 + LABELS.length * STEP) * scale()) / 2f);
    }

    private int[] themeButton(int i) {
        return new int[]{width - 190 + i * 62, height - 22, 58, 16};
    }

    private static boolean inside(double x, double y, int[] b) {
        return x >= b[0] && x < b[0] + b[2] && y >= b[1] && y < b[1] + b[3];
    }

    @Override
    public void render(DrawContext c, int mouseX, int mouseY, float delta) {
        background(c, width, height);
        float k = scale();
        double mx = (mouseX - 6) / k, my = (mouseY - columnTop()) / k;

        String name = client.getSession().getUsername();
        Draw.round(c, 6, 6, Draw.width(name) + 30, 16, 8, 0xB00E0F18);
        Images.avatar(c, 9, 8, 12, 1f);
        Draw.text(c, name, 25, 10, Draw.WHITE);

        Draw.begin(c, 6, columnTop(), k);
        Images.logo(c, 0, 2, 22, k);
        Draw.text(c, "AstrixVisuals", 25, 9, Draw.WHITE);
        int accent = accent();
        for (int i = 0; i < LABELS.length; i++) {
            int y = 34 + i * STEP;
            boolean over = mx >= 0 && mx < BUTTON_W && my >= y && my < y + BUTTON_H;
            hover[i] += ((over ? 1f : 0f) - hover[i]) * Math.min(1f, delta * 0.5f);
            float t = hover[i];
            Draw.round(c, 0, y, BUTTON_W + t * 6, BUTTON_H, 8.5f, 0xC00E0F18);
            if (t > 0.02f) Draw.round(c, 0, y, BUTTON_W + t * 6, BUTTON_H, 8.5f, (int) (t * 230) << 24 | accent);
            Images.icon(c, ICONS[i], 7 + Math.round(t * 3), y + 4, 9, k, Draw.WHITE);
            Draw.text(c, LABELS[i], 21 + Math.round(t * 3), y + 5, over ? Draw.WHITE : 0xFFC9C7D8);
        }
        Draw.text(c, note, 0, 36 + LABELS.length * STEP, Draw.WHITE);
        Draw.end(c);

        Draw.round(c, width - 194, height - 24, 190, 20, 10, 0xB00E0F18);
        for (int i = 0; i < THEMES.length; i++) {
            int[] b = themeButton(i);
            if (i == theme()) Draw.round(c, b[0], b[1], b[2], b[3], 8, 0xFF000000 | accent);
            else if (inside(mouseX, mouseY, b)) Draw.round(c, b[0], b[1], b[2], b[3], 8, 0x33FFFFFF);
            Draw.text(c, THEMES[i], b[0] + (b[2] - Draw.width(THEMES[i])) / 2, b[1] + 4, Draw.WHITE);
        }
        Draw.text(c, "Astrix Visuals " + SharedConstants.getGameVersion().getName(), 6, height - 12, 0xFFC9C7D8);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) return false;
        for (int i = 0; i < THEMES.length; i++) {
            if (!inside(mouseX, mouseY, themeButton(i)) || i == theme()) continue;
            previous = theme();
            themeChanged = System.currentTimeMillis();
            Config.set("menuTheme", i);
            Config.save();
            return true;
        }
        double mx = (mouseX - 6) / scale(), my = (mouseY - columnTop()) / scale();
        for (int i = 0; i < LABELS.length; i++) {
            int y = 34 + i * STEP;
            if (mx < 0 || mx >= BUTTON_W || my < y || my >= y + BUTTON_H) continue;
            switch (i) {
                case 0 -> client.setScreen(new SelectWorldScreen(this));
                case 1 -> client.setScreen(new MultiplayerScreen(this));
                case 2 -> mods();
                case 3 -> client.setScreen(new AccountScreen(this));
                case 4 -> client.setScreen(new OptionsScreen(this, client.options));
                default -> client.scheduleStop();
            }
            return true;
        }
        return false;
    }

    /** The list of mods belongs to Mod Menu, when it is installed. */
    private void mods() {
        try {
            Object screen = Class.forName("com.terraformersmc.modmenu.api.ModMenuApi")
                    .getMethod("createModsScreen", Screen.class).invoke(null, this);
            client.setScreen((Screen) screen);
        } catch (ReflectiveOperationException e) {
            note = "Для списка модов установите Mod Menu";
        }
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }
}
