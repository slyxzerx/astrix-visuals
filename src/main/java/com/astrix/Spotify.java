package com.astrix;

import com.sun.jna.Library;
import com.sun.jna.Native;
import com.sun.jna.Platform;
import com.sun.jna.Pointer;

/** Shows and controls whatever music Windows is playing, from any app (Windows only). */
public final class Spotify {
    public static final int PREVIOUS = 0xB1, PLAY = 0xB3, NEXT = 0xB0, QUIETER = 0xAE, LOUDER = 0xAF;

    private interface Keys extends Library {
        void keybd_event(byte key, byte scan, int flags, Pointer extra);
    }

    public static volatile boolean running;
    public static volatile boolean playing;
    public static volatile String song = "";
    private static Keys keys;
    public static volatile String art = "";
    private static volatile double position, length;
    private static volatile long updated;

    public static float progress() {
        if (length <= 0) return 0f;
        double now = position + (playing ? (System.currentTimeMillis() - updated) / 1000.0 : 0);
        return (float) Math.max(0, Math.min(1, now / length));
    }

    public static String clock(float share) {
        int seconds = (int) (length * share);
        return String.format("%d:%02d", seconds / 60, seconds % 60);
    }

    private static Process script(String... args) throws java.io.IOException {
        java.nio.file.Path file = Config.dir().resolve("astrix-media.ps1");
        try (java.io.InputStream in = Spotify.class.getResourceAsStream("/assets/astrix/media.ps1")) {
            java.nio.file.Files.copy(in, file, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        }
        java.util.List<String> command = new java.util.ArrayList<>(java.util.List.of(
                "powershell", "-NoProfile", "-ExecutionPolicy", "Bypass", "-File", file.toString()));
        command.addAll(java.util.List.of(args));
        return new ProcessBuilder(command).redirectError(ProcessBuilder.Redirect.appendTo(Config.dir().resolve("astrix-media.log").toFile())).start();
    }

    public static void seek(float share) {
        if (!Platform.isWindows() || length <= 0) return;
        position = length * share;
        updated = System.currentTimeMillis();
        try {
            script("-Seek", String.valueOf((long) (position * 10_000_000L)));
        } catch (java.io.IOException e) {
            System.err.println("Astrix: seek failed: " + e.getMessage());
        }
    }

    /** Moves the song forwards or backwards. */
    public static void skip(int seconds) {
        if (length > 0) seek((float) Math.max(0, Math.min(1, progress() + seconds / length)));
    }

    private static void watch() {
        try {
            Process process = script("-ParentId", String.valueOf(ProcessHandle.current().pid()));
            Runtime.getRuntime().addShutdownHook(new Thread(process::destroy));
            var reader = new java.io.BufferedReader(new java.io.InputStreamReader(
                    process.getInputStream(), java.nio.charset.StandardCharsets.UTF_8));
            String line;
            while ((line = reader.readLine()) != null) {
                String[] part = line.split("\t", -1);
                if (part.length < 5) continue;
                try {
                    position = Double.parseDouble(part[1]);
                    length = Double.parseDouble(part[2]);
                    updated = System.currentTimeMillis();
                } catch (NumberFormatException e) {
                    continue;
                }
                song = part[0];
                playing = part[3].equals("1");
                art = part[4];
                running = !song.isEmpty();
            }
        } catch (java.io.IOException e) {
            System.err.println("Astrix: media info not available: " + e.getMessage());
        }
    }

    public static void start() {
        if (!Platform.isWindows()) return;
        Thread media = new Thread(Spotify::watch, "astrix-media");
        media.setDaemon(true);
        media.start();
    }

    public static void press(int key) {
        if (!Platform.isWindows()) return;
        if (key == QUIETER || key == LOUDER) {
            // Volume of the player itself, not of Windows
            try {
                script("-Volume", key == LOUDER ? "0.1" : "-0.1");
            } catch (java.io.IOException e) {
                System.err.println("Astrix: volume not changed: " + e.getMessage());
            }
            return;
        }
        if (keys == null) keys = Native.load("user32", Keys.class);
        keys.keybd_event((byte) key, (byte) 0, 1, null);
        keys.keybd_event((byte) key, (byte) 0, 3, null);
    }
}
