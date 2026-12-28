package com.astrix;

import com.sun.jna.Library;
import com.sun.jna.Native;
import com.sun.jna.Platform;
import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.Kernel32;
import com.sun.jna.platform.win32.Kernel32Util;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinNT;
import com.sun.jna.ptr.IntByReference;

/** Reads the song from the Spotify window title and controls it with media keys (Windows only). */
public final class Spotify {
    public static final int PREVIOUS = 0xB1, PLAY = 0xB3, NEXT = 0xB0, QUIETER = 0xAE, LOUDER = 0xAF;

    private interface Keys extends Library {
        void keybd_event(byte key, byte scan, int flags, Pointer extra);
    }

    public static volatile boolean running;
    public static volatile boolean playing;
    public static volatile String song = "";
    private static Keys keys;

    public static void start() {
        if (!Platform.isWindows()) return;
        Thread thread = new Thread(() -> {
            while (true) {
                try {
                    if (Config.on[Config.SPOTIFY]) poll();
                    Thread.sleep(1000);
                } catch (InterruptedException e) {
                    return;
                } catch (Throwable e) {
                    System.err.println("Astrix: Spotify not readable: " + e);
                    return;
                }
            }
        }, "astrix-spotify");
        thread.setDaemon(true);
        thread.start();
    }

    private static void poll() {
        String[] found = {null};
        User32.INSTANCE.EnumWindows((window, data) -> {
            char[] buffer = new char[512];
            User32.INSTANCE.GetClassName(window, buffer, buffer.length);
            if (!Native.toString(buffer).startsWith("Chrome_WidgetWin")) return true;
            User32.INSTANCE.GetWindowText(window, buffer, buffer.length);
            String title = Native.toString(buffer);
            if (title.isEmpty()) return true;
            IntByReference pid = new IntByReference();
            User32.INSTANCE.GetWindowThreadProcessId(window, pid);
            WinNT.HANDLE process = Kernel32.INSTANCE.OpenProcess(0x1000, false, pid.getValue());
            if (process == null) return true;
            try {
                if (Kernel32Util.QueryFullProcessImageName(process, 0).toLowerCase().endsWith("spotify.exe")) {
                    found[0] = title;
                    return !title.contains(" - ");
                }
            } finally {
                Kernel32.INSTANCE.CloseHandle(process);
            }
            return true;
        }, null);
        running = found[0] != null;
        playing = running && found[0].contains(" - ");
        if (playing) song = found[0];
    }

    public static void press(int key) {
        if (!Platform.isWindows()) return;
        if (keys == null) keys = Native.load("user32", Keys.class);
        keys.keybd_event((byte) key, (byte) 0, 1, null);
        keys.keybd_event((byte) key, (byte) 0, 3, null);
    }
}
