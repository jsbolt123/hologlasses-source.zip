package dev.hologlasses;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class Config {
    public int size = 80;
    public int background = 60;
    public boolean glassesOn = false;
    public boolean frameInView = false;
    public boolean scanlines = false;
    public boolean mini = false;
    public int miniCorner = 3; // 0 TL, 1 TR, 2 BL, 3 BR
    public int miniSize = 90;
    public int hologram = 0;
    public int frames = 0;
    public int videoVolume = 70;
    public int panelX = 0;
    public int panelY = 0;
    public List<String> friends = new ArrayList<>();
    public List<String> chats = new ArrayList<>(); // friend \t who \t text

    public static final int[] HOLOGRAM = {0xFF37E6E6, 0xFF35E66B, 0xFFFF3D7F, 0xFFFFB020, 0xFFC77DFF, 0xFFFFF1DC};

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public static Path dir() {
        Path p = FabricLoader.getInstance().getGameDir().resolve("hologlasses");
        try {
            Files.createDirectories(p.resolve("photos"));
            Files.createDirectories(p.resolve("feed"));
        } catch (IOException e) {
            HoloGlasses.LOG.warn("Could not create folders", e);
        }
        return p;
    }

    public static Config load() {
        Path file = dir().resolve("config.json");
        try {
            if (Files.exists(file)) {
                Config c = GSON.fromJson(Files.readString(file), Config.class);
                if (c != null) return c;
            }
        } catch (Exception e) {
            HoloGlasses.LOG.warn("Bad config, using defaults", e);
        }
        return new Config();
    }

    public void save() {
        try {
            Files.writeString(dir().resolve("config.json"), GSON.toJson(this));
        } catch (IOException e) {
            HoloGlasses.LOG.warn("Could not save config", e);
        }
    }

    public int accent() {
        return HOLOGRAM[Math.floorMod(hologram, HOLOGRAM.length)];
    }
}
