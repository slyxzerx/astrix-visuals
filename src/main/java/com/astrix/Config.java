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
    public static final int[] COLORS = {0xFFA78BFA, 0xFF5EEAD4, 0xFFF9A8D4, 0xFFFBBF24};
    public static boolean[] on = {true, true, true, true};
    public static boolean hud = true;
    public static int color = 0;

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("astrix.properties");
    }

    public static int accent() {
        return COLORS[color];
    }

    public static void load() {
        if (!Files.exists(file())) return;
        Properties p = new Properties();
        try (Reader r = Files.newBufferedReader(file())) {
            p.load(r);
            for (int i = 0; i < on.length; i++) on[i] = Boolean.parseBoolean(p.getProperty("m" + i, "true"));
            hud = Boolean.parseBoolean(p.getProperty("hud", "true"));
            color = Math.floorMod(Integer.parseInt(p.getProperty("color", "0")), COLORS.length);
        } catch (IOException | NumberFormatException e) {
            System.err.println("Astrix: config not loaded: " + e.getMessage());
        }
    }

    public static void save() {
        Properties p = new Properties();
        for (int i = 0; i < on.length; i++) p.setProperty("m" + i, String.valueOf(on[i]));
        p.setProperty("hud", String.valueOf(hud));
        p.setProperty("color", String.valueOf(color));
        try (Writer w = Files.newBufferedWriter(file())) {
            p.store(w, "Astrix");
        } catch (IOException e) {
            System.err.println("Astrix: config not saved: " + e.getMessage());
        }
    }
}
