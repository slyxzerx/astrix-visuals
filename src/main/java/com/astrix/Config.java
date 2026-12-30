package com.astrix;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

public final class Config {
    public static final int BRAND = 0, COORDS = 1, KEYS = 2, EFFECTS = 3, SPOTIFY = 4, HOTBAR = 5, ARMOR = 6,
            TARGET = 7, KEYSTROKES = 8, COOLDOWNS = 9, TNT = 10, SATURATION = 11, INVENTORY = 12, TOTEMS = 13,
            FALL = 14, HITS = 15, PROGRESS = 16, COMBO = 17, COUNT = 18;
    public static final String[] NAMES = {"Watermark", "Координаты", "Hotkeys", "Potions", "Music Helper", "Кастом хотбар",
            "Armor HUD", "Target HUD", "Keystrokes", "Cooldowns", "TNT Timer", "Saturation", "Inventory HUD",
            "Totem Bar", "Fall Damage", "Hit Stats", "Use Progress", "Hits"};

    public static boolean hud = true;
    public static boolean grid = true;
    public static float hue = 0.72f;
    public static boolean[] on = new boolean[COUNT];
    public static float[] size = new float[COUNT];
    public static float[] opacity = new float[COUNT];
    public static float[] blur = new float[COUNT];
    public static float[][] pos = defaults();
    public static String avatar = "";
    public static final List<String> friends = new ArrayList<>();
    private static final Properties extra = new Properties();

    static {
        for (int i = 0; i < COUNT; i++) {
            on[i] = i <= KEYSTROKES;
            size[i] = 1f;
            opacity[i] = 0.75f;
            blur[i] = 0.5f;
        }
    }

    public static float[][] defaults() {
        return new float[][]{{0.01f, 0.07f}, {0.01f, 0.90f}, {0.99f, 0.02f}, {0.99f, 0.30f}, {0.01f, 0.19f}, {0.5f, 1f},
                {0.70f, 0.90f}, {0.62f, 0.62f}, {0.01f, 0.70f}, {0.01f, 0.45f}, {0.5f, 0.12f}, {0.30f, 0.90f},
                {0.99f, 0.72f}, {0.99f, 0.55f}, {0.5f, 0.68f}, {0.01f, 0.55f}, {0.5f, 0.60f}, {0.38f, 0.62f}};
    }

    public static Path dir() {
        return FabricLoader.getInstance().getConfigDir();
    }

    /** Key of the panel or feature being drawn; null means the menu itself. */
    private static String drawing;

    /** Every panel and feature has its own colours; null goes back to the menu colours. */
    public static void use(String key) {
        drawing = key;
    }

    private static int stored(String key, int fallback) {
        try {
            return 0xFF000000 | Integer.parseInt(text(key, ""), 16);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    /** Main colour of a feature, any colour including white and black. */
    public static int colorOf(String key) {
        int fallback = key.equals("hitRange.hit") || key.equals("lowHp") ? 0xFFFF2A2A
                : key.equals("hitRange") ? 0xFF4CFF4C
                : java.awt.Color.HSBtoRGB(num(key + ".hue", key.equals("enchant") ? num("enchantHue", hue) : hue),
                key.equals("menu") ? 0.45f : 0.7f, 1f);
        return stored(key + ".rgb", fallback);
    }

    /** Background colour of a panel; follows the menu background until chosen. */
    public static int backOf(String key) {
        return stored(key + ".bg", stored("menu.bg", 0xFF0E0D1A));
    }

    public static void setColor(String entry, int rgb) {
        setText(entry, String.format("%06X", rgb & 0xFFFFFF));
    }

    public static int accent() {
        return colorOf(drawing == null ? "menu" : drawing);
    }

    public static int background(float alpha) {
        return ((int) (alpha * 255) << 24) | (backOf(drawing == null ? "menu" : drawing) & 0xFFFFFF);
    }

    public static boolean flag(String key) {
        return Boolean.parseBoolean(extra.getProperty(key, "false"));
    }

    public static void toggle(String key) {
        extra.setProperty(key, String.valueOf(!flag(key)));
        save();
    }

    public static float num(String key, float fallback) {
        try {
            return Float.parseFloat(extra.getProperty(key, String.valueOf(fallback)));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    public static void set(String key, float value) {
        extra.setProperty(key, String.valueOf(value));
    }

    private static float read(String key, float fallback, float min, float max) {
        return Math.max(min, Math.min(max, num(key, fallback)));
    }

    public static String text(String key, String fallback) {
        return extra.getProperty(key, fallback);
    }

    public static void setText(String key, String value) {
        extra.setProperty(key, value);
    }

    private static Path profiles() {
        return dir().resolve("astrix-profiles");
    }

    public static List<String> profileNames() {
        try (var files = Files.list(profiles())) {
            return files.map(f -> f.getFileName().toString()).filter(n -> n.endsWith(".properties"))
                    .map(n -> n.substring(0, n.length() - 11)).sorted().toList();
        } catch (IOException e) {
            return List.of();
        }
    }

    public static void saveProfile(String name) {
        save();
        try {
            Files.createDirectories(profiles());
            Files.copy(dir().resolve("astrix.properties"), profiles().resolve(name + ".properties"),
                    java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            setText("profile", name);
            save();
        } catch (IOException e) {
            System.err.println("Astrix: profile not saved: " + e.getMessage());
        }
    }

    public static void loadProfile(String name) {
        // Remember the player's original game options, which must survive a profile switch
        Properties originals = new Properties();
        for (String key : extra.stringPropertyNames()) if (personal(key) && !key.equals("profile")) originals.setProperty(key, extra.getProperty(key));
        try {
            Files.copy(profiles().resolve(name + ".properties"), dir().resolve("astrix.properties"),
                    java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            System.err.println("Astrix: profile not loaded: " + e.getMessage());
            return;
        }
        extra.clear();
        load();
        extra.putAll(originals);
        setText("profile", name);
        save();
    }

    public static void deleteProfile(String name) {
        try {
            Files.deleteIfExists(profiles().resolve(name + ".properties"));
        } catch (IOException e) {
            System.err.println("Astrix: profile not deleted: " + e.getMessage());
        }
    }

    private static boolean personal(String key) {
        return key.equals("friends") || key.equals("avatar") || key.equals("profile") || key.equals("lang") || key.endsWith("Was");
    }

    /** A saved config as one line of text that can be sent to a friend. */
    public static String export(String name) {
        try (Reader in = Files.newBufferedReader(profiles().resolve(name + ".properties"))) {
            Properties p = new Properties();
            p.load(in);
            p.stringPropertyNames().stream().filter(Config::personal).forEach(p::remove);
            var bytes = new java.io.ByteArrayOutputStream();
            try (var zip = new java.io.OutputStreamWriter(new java.util.zip.GZIPOutputStream(bytes), "UTF-8")) {
                p.store(zip, name);
            }
            return "ASTRIX:" + java.util.Base64.getEncoder().encodeToString(bytes.toByteArray());
        } catch (IOException e) {
            return "";
        }
    }

    /** Saves a received code as a new config; returns its name, or null when the code is wrong. */
    public static String importProfile(String code, String wanted) {
        if (code == null || !code.trim().startsWith("ASTRIX:") || code.length() > 100000) return null;
        try (var in = new java.util.zip.GZIPInputStream(new java.io.ByteArrayInputStream(
                java.util.Base64.getDecoder().decode(code.trim().substring(7))))) {
            Properties p = new Properties();
            p.load(new java.io.StringReader(new String(in.readNBytes(200000), "UTF-8")));
            p.stringPropertyNames().stream().filter(Config::personal).forEach(p::remove);
            String base = wanted.matches("[\\p{L}\\p{N}_ -]{1,24}") ? wanted : "Импорт";
            String name = base;
            for (int i = 2; profileNames().contains(name); i++) name = base + " " + i;
            Files.createDirectories(profiles());
            try (Writer out = Files.newBufferedWriter(profiles().resolve(name + ".properties"))) {
                p.store(out, "Astrix");
            }
            return name;
        } catch (IOException | IllegalArgumentException e) {
            return null;
        }
    }

    public static void load() {
        Path file = dir().resolve("astrix.properties");
        if (!Files.exists(file)) return;
        try (Reader r = Files.newBufferedReader(file)) {
            extra.load(r);
        } catch (IOException e) {
            System.err.println("Astrix: config not loaded: " + e.getMessage());
            return;
        }
        // The hand can now move twice as far: keep positions saved by older versions
        if (!flag("handRange2")) {
            for (String key : new String[]{"hand.0", "hand.1"}) {
                if (extra.containsKey(key)) set(key, 0.5f + (num(key, 0.5f) - 0.5f) / 2f);
            }
            extra.setProperty("handRange2", "true");
        }
        hud = Boolean.parseBoolean(extra.getProperty("hud", "true"));
        grid = Boolean.parseBoolean(extra.getProperty("grid", "true"));
        hue = read("hue", hue, 0, 1);
        avatar = extra.getProperty("avatar", "");
        for (int i = 0; i < COUNT; i++) {
            on[i] = Boolean.parseBoolean(extra.getProperty("m" + i, String.valueOf(on[i])));
            size[i] = read("s" + i, 1f, 0.6f, 1.8f);
            opacity[i] = read("o" + i, 0.75f, 0, 1);
            blur[i] = read("b" + i, 0.5f, 0, 1);
            pos[i][0] = read("x" + i, pos[i][0], 0, 1);
            pos[i][1] = read("y" + i, pos[i][1], 0, 1);
        }
        friends.clear();
        for (String name : extra.getProperty("friends", "").split(",")) if (!name.isBlank()) friends.add(name);
    }

    public static void save() {
        extra.setProperty("handRange2", "true");
        extra.setProperty("hud", String.valueOf(hud));
        extra.setProperty("grid", String.valueOf(grid));
        extra.setProperty("hue", String.valueOf(hue));
        extra.setProperty("avatar", avatar);
        for (int i = 0; i < COUNT; i++) {
            extra.setProperty("m" + i, String.valueOf(on[i]));
            set("s" + i, size[i]);
            set("o" + i, opacity[i]);
            set("b" + i, blur[i]);
            set("x" + i, pos[i][0]);
            set("y" + i, pos[i][1]);
        }
        extra.setProperty("friends", String.join(",", friends));
        try (Writer w = Files.newBufferedWriter(dir().resolve("astrix.properties"))) {
            extra.store(w, "Astrix");
        } catch (IOException e) {
            System.err.println("Astrix: config not saved: " + e.getMessage());
        }
    }
}
