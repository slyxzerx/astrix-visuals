package com.astrix;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Properties;

public final class Config {
    public static final int BRAND = 0, COORDS = 1, KEYS = 2, EFFECTS = 3, SPOTIFY = 4, HOTBAR = 5, COUNT = 6;
    public static final String[] NAMES = {"Панель Astrix", "Координаты", "Горячие клавиши", "Эффекты", "Spotify", "Кастом хотбар"};

    public static boolean hud = true;
    /** Extra switches and numbers, stored by name. */
    private static final Properties extra = new Properties();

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
    public static boolean hotbarAnimation = true;
    public static float hue = 0.72f;
    public static boolean grid = true;
    public static boolean customTime = false;
    public static boolean customRain = false;
    public static float time = 0.25f;
    public static float rain = 1f;
    public static boolean[] on = new boolean[COUNT];
    public static float[] size = new float[COUNT];
    public static float[] opacity = new float[COUNT];
    public static float[] blur = new float[COUNT];
    public static float[][] pos = defaults();
    public static String avatar = "";
    public static final List<String> friends = new ArrayList<>();

    static {
        Arrays.fill(on, true);
        Arrays.fill(size, 1f);
        Arrays.fill(opacity, 0.75f);
        Arrays.fill(blur, 0.5f);
    }

    public static float[][] defaults() {
        return new float[][]{{0.01f, 0.02f}, {0.01f, 0.90f}, {0.99f, 0.02f}, {0.99f, 0.30f}, {0.01f, 0.14f}, {0.5f, 1f}};
    }

    public static Path dir() {
        return FabricLoader.getInstance().getConfigDir();
    }

    public static int accent() {
        return java.awt.Color.HSBtoRGB(hue, 0.45f, 1.0f) | 0xFF000000;
    }

    public static int background(float alpha) {
        return ((int) (alpha * 255) << 24) | 0x0E0D1A;
    }

    private static float read(Properties p, String key, float fallback, float min, float max) {
        try {
            return Math.max(min, Math.min(max, Float.parseFloat(p.getProperty(key, String.valueOf(fallback)))));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    public static void load() {
        Path file = dir().resolve("astrix.properties");
        if (!Files.exists(file)) return;
        Properties p = new Properties();
        try (Reader r = Files.newBufferedReader(file)) {
            p.load(r);
        } catch (IOException e) {
            System.err.println("Astrix: config not loaded: " + e.getMessage());
            return;
        }
        extra.putAll(p);
        hud = Boolean.parseBoolean(p.getProperty("hud", "true"));
        hotbarAnimation = Boolean.parseBoolean(p.getProperty("anim", "true"));
        hue = read(p, "hue", hue, 0, 1);
        avatar = p.getProperty("avatar", "");
        grid = Boolean.parseBoolean(p.getProperty("grid", "true"));
        customTime = Boolean.parseBoolean(p.getProperty("customTime", "false"));
        customRain = Boolean.parseBoolean(p.getProperty("customRain", "false"));
        time = read(p, "time", time, 0, 1);
        rain = read(p, "rain", rain, 0, 1);
        for (int i = 0; i < COUNT; i++) {
            on[i] = Boolean.parseBoolean(p.getProperty("m" + i, "true"));
            size[i] = read(p, "s" + i, 1f, 0.6f, 1.8f);
            opacity[i] = read(p, "o" + i, 0.75f, 0, 1);
            blur[i] = read(p, "b" + i, 0.5f, 0, 1);
            pos[i][0] = read(p, "x" + i, pos[i][0], 0, 1);
            pos[i][1] = read(p, "y" + i, pos[i][1], 0, 1);
        }
        friends.clear();
        for (String name : p.getProperty("friends", "").split(",")) if (!name.isBlank()) friends.add(name);
    }

    public static void save() {
        Properties p = new Properties();
        p.putAll(extra);
        p.setProperty("hud", String.valueOf(hud));
        p.setProperty("anim", String.valueOf(hotbarAnimation));
        p.setProperty("hue", String.valueOf(hue));
        p.setProperty("avatar", avatar);
        p.setProperty("grid", String.valueOf(grid));
        p.setProperty("customTime", String.valueOf(customTime));
        p.setProperty("customRain", String.valueOf(customRain));
        p.setProperty("time", String.valueOf(time));
        p.setProperty("rain", String.valueOf(rain));
        for (int i = 0; i < COUNT; i++) {
            p.setProperty("m" + i, String.valueOf(on[i]));
            p.setProperty("s" + i, String.valueOf(size[i]));
            p.setProperty("o" + i, String.valueOf(opacity[i]));
            p.setProperty("b" + i, String.valueOf(blur[i]));
            p.setProperty("x" + i, String.valueOf(pos[i][0]));
            p.setProperty("y" + i, String.valueOf(pos[i][1]));
        }
        p.setProperty("friends", String.join(",", friends));
        try (Writer w = Files.newBufferedWriter(dir().resolve("astrix.properties"))) {
            p.store(w, "Astrix");
        } catch (IOException e) {
            System.err.println("Astrix: config not saved: " + e.getMessage());
        }
    }
}
