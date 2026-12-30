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

/** The title screen of the client: background, nickname and buttons. */
public class MainMenu extends Screen {
    private static final Identifier BACKGROUND = Identifier.of("astrix", "textures/ui/menu_bg.png");
    private static final String[] LABELS = {"Одиночная игра", "Сетевая игра", "Моды", "Аккаунты", "Настройки", "Выход"};
    private static final String[] ICONS = {"m_play", "m_world", "m_mods", "m_account", "settings", "m_exit"};
    private final float[] hover = new float[LABELS.length];
    private String note = "";

    public MainMenu() {
        super(Text.literal("Astrix Visuals"));
    }

    static int accent() {
        return Config.text("mainBg.rgb", "").isEmpty() ? 0x9B4DFF : Config.colorOf("mainBg") & 0xFFFFFF;
    }

    /** Picture that covers the whole window without stretching, washed with the chosen colour. */
    static void background(DrawContext c, int width, int height) {
        float k = Math.max(width / 1920f, height / 1080f);
        int w = (int) Math.ceil(1920 * k), h = (int) Math.ceil(1080 * k);
        c.drawTexture(RenderLayer::getGuiTextured, BACKGROUND, (width - w) / 2, (height - h) / 2, 0f, 0f, w, h, 1920, 1080, 1920, 1080, -1);
        if (!Config.text("mainBg.rgb", "").isEmpty()) c.fill(0, 0, width, height, 0x55000000 | accent());
    }

    /** Shrinks everything on low windows so the buttons always fit. */
    private float scale() {
        return Math.min(1f, height / 290f);
    }

    /** Button rectangle in the coordinates of the column: x, y, width, height. */
    private int[] box(int i) {
        return switch (i) {
            case 0 -> new int[]{0, 108, 180, 22};
            case 1 -> new int[]{0, 134, 180, 22};
            case 2 -> new int[]{0, 160, 88, 22};
            case 3 -> new int[]{92, 160, 88, 22};
            case 4 -> new int[]{0, 186, 180, 22};
            default -> new int[]{0, 212, 180, 22};
        };
    }

    private int originX() {
        return Math.round(width / 2f - 90 * scale());
    }

    private int originY() {
        return Math.round((height - 240 * scale()) / 2f);
    }

    @Override
    public void render(DrawContext c, int mouseX, int mouseY, float delta) {
        background(c, width, height);
        float k = scale();
        double mx = (mouseX - originX()) / k, my = (mouseY - originY()) / k;
        String version = SharedConstants.getGameVersion().getName();

        Draw.begin(c, originX(), originY(), k);
        Images.logo(c, 30, 4, 28, k);
        Draw.text(c, "Astrix", 64, 6, Draw.WHITE);
        Draw.text(c, "Visuals", 64, 18, Config.accent());
        Draw.round(c, 104, 8, 1, 20, 0, 0x55FFFFFF);
        Draw.text(c, version, 112, 12, Config.accent());
        Draw.end(c);

        // The nickname, large
        String name = client.getSession().getUsername();
        float big = k * Math.min(4f, 230f / Math.max(1, Draw.width(name)));
        Draw.begin(c, originX() + Math.round(90 * k - Draw.width(name) * big / 2), originY() + Math.round(48 * k), big);
        Draw.text(c, name, 0, 0, 0xFFD9D2F5);
        Draw.end(c);

        Draw.begin(c, originX(), originY(), k);
        int accent = accent();
        for (int i = 0; i < LABELS.length; i++) {
            int[] b = box(i);
            boolean over = mx >= b[0] && mx < b[0] + b[2] && my >= b[1] && my < b[1] + b[3];
            hover[i] += ((over ? 1f : 0f) - hover[i]) * Math.min(1f, delta * 0.5f);
            float t = hover[i], r = b[3] / 2f;
            // Outer glow, thin bright rim, dark glass and a light streak along the top
            for (int g = 3; g >= 1 && t > 0.02f; g--) {
                Draw.round(c, b[0] - g, b[1] - g, b[2] + g * 2, b[3] + g * 2, r + g, (int) (t * (48 - g * 12)) << 24 | accent);
            }
            Draw.round(c, b[0], b[1], b[2], b[3], r, (int) (55 + t * 160) << 24 | accent);
            Draw.round(c, b[0] + 0.6f, b[1] + 0.6f, b[2] - 1.2f, b[3] - 1.2f, r - 0.6f, 0xC40D0916);
            Draw.round(c, b[0] + 0.6f, b[1] + 0.6f, b[2] - 1.2f, b[3] - 1.2f, r - 0.6f, (int) (14 + t * 56) << 24 | accent);
            Draw.round(c, b[0] + r, b[1] + 1.2f, b[2] - 2 * r, 0.7f, 0, (int) (45 + t * 90) << 24 | 0xFFFFFF);
            int text = over ? Draw.WHITE : 0xFFC9C3DA;
            int wide = Draw.width(LABELS[i]) + 18, left = b[0] + (b[2] - wide) / 2;
            Images.icon(c, ICONS[i], left, b[1] + 5, 12, k, over ? Draw.WHITE : 0xFF000000 | accent);
            Draw.text(c, LABELS[i], left + 18, b[1] + 7, text);
        }
        Draw.text(c, note, 90 - Draw.width(note) / 2, 240, Draw.MUTED);
        Draw.end(c);

        Draw.text(c, "creator: slyxzerx", 8, height - 14, Draw.MUTED);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        double mx = (mouseX - originX()) / scale(), my = (mouseY - originY()) / scale();
        for (int i = 0; i < LABELS.length && button == 0; i++) {
            int[] b = box(i);
            if (mx < b[0] || mx >= b[0] + b[2] || my < b[1] || my >= b[1] + b[3]) continue;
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
