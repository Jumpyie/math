package com.math;

import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** All settings. Saved to .minecraft/config/math.properties */
public class MathConfig {
    public static boolean hudEnabled = true;
    public static boolean chatEnabled = true;
    public static boolean detailed = false;
    public static boolean bold = true;
    public static boolean shadow = true;
    public static boolean background = true;
    public static int colorIndex = 1;
    public static int posIndex = 1;
    public static int offsetX = 0;
    public static int offsetY = 30;
    public static int seconds = 30;
    public static int batch = 64;
    public static double scale = 3.0;

    public static final String[] COLOR_NAMES = {"White", "Yellow", "Gold", "Green", "Aqua", "Red", "Pink", "Orange", "Purple"};
    public static final int[] COLORS = {0xFFFFFFFF, 0xFFFFFF55, 0xFFFFAA00, 0xFF55FF55, 0xFF55FFFF,
            0xFFFF5555, 0xFFFF55FF, 0xFFFF8800, 0xFFAA55FF};
    public static final String[] POS_NAMES = {"Top Left", "Top Center", "Top Right", "Middle Left", "Center",
            "Middle Right", "Bottom Left", "Bottom Center", "Bottom Right"};

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("math.properties");
    }

    public static void reset() {
        hudEnabled = true; chatEnabled = true; detailed = false; bold = true; shadow = true; background = true;
        colorIndex = 1; posIndex = 1; offsetX = 0; offsetY = 30; seconds = 30; batch = 64; scale = 3.0;
    }

    private static int clamp(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }

    public static void load() {
        try {
            Path f = file();
            if (!Files.exists(f)) { save(); return; }
            Properties p = new Properties();
            try (var in = Files.newInputStream(f)) { p.load(in); }
            hudEnabled = Boolean.parseBoolean(p.getProperty("hud_enabled", "true"));
            chatEnabled = Boolean.parseBoolean(p.getProperty("chat_enabled", "true"));
            detailed = Boolean.parseBoolean(p.getProperty("detailed", "false"));
            bold = Boolean.parseBoolean(p.getProperty("bold", "true"));
            shadow = Boolean.parseBoolean(p.getProperty("shadow", "true"));
            background = Boolean.parseBoolean(p.getProperty("background", "true"));
            colorIndex = clamp(Integer.parseInt(p.getProperty("color", "1").trim()), 0, COLORS.length - 1);
            posIndex = clamp(Integer.parseInt(p.getProperty("position", "1").trim()), 0, POS_NAMES.length - 1);
            offsetX = clamp(Integer.parseInt(p.getProperty("offset_x", "0").trim()), -600, 600);
            offsetY = clamp(Integer.parseInt(p.getProperty("offset_y", "30").trim()), -600, 600);
            seconds = clamp(Integer.parseInt(p.getProperty("seconds", p.getProperty("title_seconds", "30")).trim()), 1, 600);
            batch = clamp(Integer.parseInt(p.getProperty("batch", "64").trim()), 1, 64);
            scale = Math.max(0.5, Math.min(8.0, Double.parseDouble(p.getProperty("scale", "3.0").trim())));
        } catch (Exception ignored) { }
    }

    public static void save() {
        try {
            Properties p = new Properties();
            p.setProperty("hud_enabled", String.valueOf(hudEnabled));
            p.setProperty("chat_enabled", String.valueOf(chatEnabled));
            p.setProperty("detailed", String.valueOf(detailed));
            p.setProperty("bold", String.valueOf(bold));
            p.setProperty("shadow", String.valueOf(shadow));
            p.setProperty("background", String.valueOf(background));
            p.setProperty("color", String.valueOf(colorIndex));
            p.setProperty("position", String.valueOf(posIndex));
            p.setProperty("offset_x", String.valueOf(offsetX));
            p.setProperty("offset_y", String.valueOf(offsetY));
            p.setProperty("seconds", String.valueOf(seconds));
            p.setProperty("batch", String.valueOf(batch));
            p.setProperty("scale", String.valueOf(scale));
            try (var out = Files.newOutputStream(file())) { p.store(out, "Math mod settings"); }
        } catch (Exception ignored) { }
    }
}
