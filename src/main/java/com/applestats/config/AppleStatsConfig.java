package com.applestats.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class AppleStatsConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG_PATH = FabricLoader.getInstance().getConfigDir().resolve("applestats.json");

    public boolean trackGoldenApples = true;
    public boolean trackEnchantedApples = true;
    public boolean trackCobweb = true;
    public boolean trackWater = true;
    public boolean trackLava = true;
    public boolean trackPotions = true;
    public boolean trackTotems = true;

    public TextColorOption textColor = TextColorOption.WHITE;
    public PositionOption position = PositionOption.ABOVE_NICK;
    public int renderDistance = 32;
    public boolean showSelf = true;
    public boolean showEnemies = true;
    public boolean clientFallback = true;

    public enum TextColorOption {
        WHITE("\u0411\u0435\u043B\u044B\u0439", 0xFFFFFF),
        GOLD("\u0417\u043E\u043B\u043E\u0442\u043E\u0439", 0xFFAA00),
        AQUA("\u0413\u043E\u043B\u0443\u0431\u043E\u0439", 0x55FFFF),
        GREEN("\u0417\u0435\u043B\u0451\u043D\u044B\u0439", 0x55FF55),
        RED("\u041A\u0440\u0430\u0441\u043D\u044B\u0439", 0xFF5555),
        YELLOW("\u0416\u0451\u043B\u0442\u044B\u0439", 0xFFFF55);

        public final String label;
        public final int hex;

        TextColorOption(String label, int hex) {
            this.label = label;
            this.hex = hex;
        }

        public TextColorOption next() {
            TextColorOption[] values = values();
            return values[(this.ordinal() + 1) % values.length];
        }
    }

    public enum PositionOption {
        ABOVE_NICK("\u041D\u0430\u0434 \u043D\u0438\u043A\u043E\u043C", 0.30),
        BELOW_NICK("\u041F\u043E\u0434 \u043D\u0438\u043A\u043E\u043C", -0.28);

        public final String label;
        public final double yOffset;

        PositionOption(String label, double yOffset) {
            this.label = label;
            this.yOffset = yOffset;
        }

        public PositionOption next() {
            PositionOption[] values = values();
            return values[(this.ordinal() + 1) % values.length];
        }
    }

    public static AppleStatsConfig load() {
        if (Files.exists(CONFIG_PATH)) {
            try {
                String json = Files.readString(CONFIG_PATH);
                AppleStatsConfig loaded = GSON.fromJson(json, AppleStatsConfig.class);
                if (loaded != null) return loaded;
            } catch (IOException ignored) {
            }
        }
        AppleStatsConfig def = new AppleStatsConfig();
        def.save();
        return def;
    }

    public void save() {
        try {
            Files.createDirectories(CONFIG_PATH.getParent());
            Files.writeString(CONFIG_PATH, GSON.toJson(this));
        } catch (IOException ignored) {
        }
    }
}