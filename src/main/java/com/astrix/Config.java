package com.astrix;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public final class Config {
    public static final String[] NAMES = {"Верхняя панель", "Координаты", "Горячие клавиши", "Эффекты"};
    public static boolean[] on = {true, true, true, true};
    public static boolean hud = true;
    public static float hue = 0.72f;
    public static float opacity = 0.85f;
    public static float blur = 0.5f;
    // Position of each panel as a share of the free screen space (0..1)
    public static float[][] pos = defaults();

    public static float[][] defaults() {
        return new float[][]{{0.01f, 0.02f}, {0.01f, 0.98f}, {0.99f, 0.02f}, {0.99f, 0.30f}};
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("astrix.properties");
    }

    public static int accent() {
        return java.awt.Color.HSBtoRGB(hue, 0.45f, 1.0f) | 0xFF000000;
    }

    public static int background() {
        return ((int) (opacity * 255) << 24) | 0x0E0D1A;
    }

    private static float read(Properties p, String key, float fallback) {
        float value = Float.parseFloat(p.getProperty(key, String.valueOf(fallback)));
        return Math.max(0f, Math.min(1f, value));
    }

    public static void load() {
        if (!Files.exists(file())) return;
        Properties p = new Properties();
        try (Reader r = Files.newBufferedReader(file())) {
            p.load(r);
            for (int i = 0; i < on.length; i++) on[i] = Boolean.parseBoolean(p.getProperty("m" + i, "true"));
            hud = Boolean.parseBoolean(p.getProperty("hud", "true"));
            hue = read(p, "hue", hue);
            opacity = read(p, "opacity", opacity);
            blur = read(p, "blur", blur);
            for (int i = 0; i < pos.length; i++) {
                pos[i][0] = read(p, "x" + i, pos[i][0]);
                pos[i][1] = read(p, "y" + i, pos[i][1]);
            }
        } catch (IOException | NumberFormatException e) {
            System.err.println("Astrix: config not loaded: " + e.getMessage());
        }
    }

    public static void save() {
        Properties p = new Properties();
        for (int i = 0; i < on.length; i++) p.setProperty("m" + i, String.valueOf(on[i]));
        p.setProperty("hud", String.valueOf(hud));
        p.setProperty("hue", String.valueOf(hue));
        p.setProperty("opacity", String.valueOf(opacity));
        p.setProperty("blur", String.valueOf(blur));
        for (int i = 0; i < pos.length; i++) {
            p.setProperty("x" + i, String.valueOf(pos[i][0]));
            p.setProperty("y" + i, String.valueOf(pos[i][1]));
        }
        try (Writer w = Files.newBufferedWriter(file())) {
            p.store(w, "Astrix");
        } catch (IOException e) {
            System.err.println("Astrix: config not saved: " + e.getMessage());
        }
    }
}
