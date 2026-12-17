package com.aihunt.hot;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public final class AiHuntConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public enum SkinMode {
        RANDOM,
        UNIFIED
    }

    public int targetAiCount = 100;
    public int maxActiveEntities = 100;
    public int activationRadius = 96;
    public boolean friendlyFire = false;
    public boolean showNearNametags = true;
    public double nametagDistance = 24.0;
    public boolean hideAllUi = false;
    public SkinMode skinMode = SkinMode.RANDOM;
    public boolean unifiedSlimModel = false;
    public int reviveKillsRequired = 10;
    public int reviveTimeRequiredSec = 60;
    public int aiSkillLevel = 3; // 1=Normal, 2=Smart, 3=Veteran Manhunt
    public boolean portalChasing = true;
    public boolean freezeAi = true;
    public boolean targetCreativePlayers = false;

    public static Path configDir() {
        return FabricLoader.getInstance().getConfigDir().resolve("mc-1000ai-hunt");
    }

    public static Path configFile() {
        return configDir().resolve("config.json");
    }

    public static AiHuntConfig load() {
        try {
            Path dir = configDir();
            Files.createDirectories(dir);
            Files.createDirectories(dir.resolve("skins"));
            Path file = configFile();
            if (Files.isRegularFile(file)) {
                String json = Files.readString(file, StandardCharsets.UTF_8);
                AiHuntConfig loaded = GSON.fromJson(json, AiHuntConfig.class);
                if (loaded != null) {
                    loaded.clamp();
                    return loaded;
                }
            }
        } catch (Throwable t) {
            t.printStackTrace();
        }
        AiHuntConfig def = new AiHuntConfig();
        def.save();
        return def;
    }

    public void save() {
        try {
            clamp();
            Files.createDirectories(configDir());
            Files.writeString(configFile(), GSON.toJson(this), StandardCharsets.UTF_8);
        } catch (Throwable t) {
            t.printStackTrace();
        }
    }

    public void clamp() {
        if (targetAiCount < 1) targetAiCount = 1;
        if (targetAiCount > 1000) targetAiCount = 1000;
        if (maxActiveEntities < 1) maxActiveEntities = 1;
        if (maxActiveEntities > 1000) maxActiveEntities = 1000;
        if (activationRadius < 24) activationRadius = 24;
        if (activationRadius > 256) activationRadius = 256;
        if (nametagDistance < 4.0) nametagDistance = 4.0;
        if (nametagDistance > 96.0) nametagDistance = 96.0;
        if (reviveKillsRequired < 1) reviveKillsRequired = 1;
        if (reviveTimeRequiredSec < 5) reviveTimeRequiredSec = 5;
        if (aiSkillLevel < 1) aiSkillLevel = 1;
        if (aiSkillLevel > 3) aiSkillLevel = 3;
        if (skinMode == null) skinMode = SkinMode.RANDOM;
    }

    public String toJson() {
        return GSON.toJson(this);
    }

    public static AiHuntConfig fromJson(String json) {
        AiHuntConfig cfg = GSON.fromJson(json, AiHuntConfig.class);
        if (cfg == null) cfg = new AiHuntConfig();
        cfg.clamp();
        return cfg;
    }
}
