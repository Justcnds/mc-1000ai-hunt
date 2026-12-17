package com.aihunt.hot;

import com.aihunt.shell.AiHuntBridge;
import com.aihunt.shell.HunterEntity;
import net.minecraft.class_1011;
import net.minecraft.class_1043;
import net.minecraft.class_1068;
import net.minecraft.class_2960;
import net.minecraft.class_310;
import net.minecraft.class_8685;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class SkinManager {
    private static final List<class_8685> VANILLA_SKINS = new ArrayList<>();
    private static final List<CustomSkinEntry> EXTRA_RANDOM_SKINS = new ArrayList<>();
    private static boolean clientInitialized = false;

    private static volatile byte[] unifiedSkinBytes;
    private static volatile boolean unifiedSlim = false;
    private static volatile class_2960 unifiedTextureId = null;
    private static volatile boolean unifiedDirty = false;
    private static int unifiedVersion = 0;

    private static final class_2960 FALLBACK_TEXTURE =
            new class_2960("minecraft", "textures/entity/player/wide/steve.png");

    private record CustomSkinEntry(class_2960 id, boolean slim) {}

    public static void initServerDefaults() {
        Path savedUnified = AiHuntConfig.configDir().resolve("unified_skin.png");
        if (Files.isRegularFile(savedUnified)) {
            try {
                byte[] bytes = Files.readAllBytes(savedUnified);
                if (isValidSkinPng(bytes)) {
                    unifiedSkinBytes = bytes;
                    return;
                }
            } catch (Throwable t) {
                t.printStackTrace();
            }
        }
        unifiedSkinBytes = generateDefaultHunterPngBytes();
    }

    public static void onClientInit() {
        if (clientInitialized) return;
        clientInitialized = true;
        initVanillaSkins();
        loadExtraRandomSkins();
        if (unifiedSkinBytes == null) {
            initServerDefaults();
        }
        unifiedDirty = true;
    }

    private static void initVanillaSkins() {
        VANILLA_SKINS.clear();
        boolean[] seen = new boolean[18];
        int found = 0;
        for (long l = 0; l < 5000 && found < 18; l++) {
            UUID u = new UUID(0x424242420000L + l, l * 31L + 7L);
            int idx = Math.floorMod(u.hashCode(), 18);
            if (!seen[idx]) {
                seen[idx] = true;
                VANILLA_SKINS.add(class_1068.method_4648(u));
                found++;
            }
        }
    }

    public static void loadExtraRandomSkins() {
        EXTRA_RANDOM_SKINS.clear();
        class_310 mc = class_310.method_1551();
        if (mc == null || mc.method_1531() == null) return;
        Path dir = AiHuntConfig.configDir().resolve("skins");
        if (!Files.isDirectory(dir)) return;
        try (var stream = Files.list(dir)) {
            int i = 0;
            for (Path p : stream.toList()) {
                if (!Files.isRegularFile(p)) continue;
                String name = p.getFileName().toString().toLowerCase();
                if (!name.endsWith(".png")) continue;
                byte[] bytes = Files.readAllBytes(p);
                class_1011 img = class_1011.method_4309(new ByteArrayInputStream(bytes));
                if ((img.method_4307() == 64 && img.method_4323() == 64)
                        || (img.method_4307() == 64 && img.method_4323() == 32)) {
                    boolean slim = name.contains("_slim") || name.contains("alex");
                    class_2960 id = new class_2960(AiHuntBridge.MOD_ID, "dynamic_random_" + (i++));
                    mc.method_1531().method_4616(id, new class_1043(img));
                    EXTRA_RANDOM_SKINS.add(new CustomSkinEntry(id, slim));
                } else {
                    img.close();
                }
            }
        } catch (Throwable t) {
            t.printStackTrace();
        }
    }

    public static byte[] getUnifiedSkinBytes() {
        if (unifiedSkinBytes == null) {
            initServerDefaults();
        }
        return unifiedSkinBytes;
    }

    public static void applyUnifiedSkinBytes(byte[] pngBytes, boolean slim) {
        if (pngBytes == null || !isValidSkinPng(pngBytes)) return;
        unifiedSkinBytes = pngBytes;
        unifiedSlim = slim;
        unifiedDirty = true;
        try {
            Files.createDirectories(AiHuntConfig.configDir());
            Files.write(AiHuntConfig.configDir().resolve("unified_skin.png"), pngBytes);
        } catch (Throwable ignored) {
        }
    }

    public static boolean isValidSkinPng(byte[] bytes) {
        if (bytes == null || bytes.length < 32 || bytes.length > 2 * 1024 * 1024) return false;
        try {
            BufferedImage bi = ImageIO.read(new ByteArrayInputStream(bytes));
            if (bi == null) return false;
            return bi.getWidth() == 64 && (bi.getHeight() == 64 || bi.getHeight() == 32);
        } catch (Throwable t) {
            return false;
        }
    }

    public static void ensureClientTextureUploaded() {
        if (!unifiedDirty) return;
        class_310 mc = class_310.method_1551();
        if (mc == null || mc.method_1531() == null || unifiedSkinBytes == null) return;
        unifiedDirty = false;
        try {
            class_1011 img = class_1011.method_4309(new ByteArrayInputStream(unifiedSkinBytes));
            class_2960 id = new class_2960(AiHuntBridge.MOD_ID, "unified_skin_" + (++unifiedVersion));
            mc.method_1531().method_4616(id, new class_1043(img));
            unifiedTextureId = id;
        } catch (Throwable t) {
            t.printStackTrace();
        }
    }

    private static final java.util.Map<Integer, class_2960> SKIN_TEX_CACHE = new java.util.HashMap<>();
    private static final java.util.Map<Integer, Boolean> SKIN_SLIM_CACHE = new java.util.HashMap<>();
    private static int cachedModeEpoch = -1;

    private static int currentCacheEpoch(AiHuntConfig cfg) {
        return unifiedVersion * 31 + (cfg.skinMode == AiHuntConfig.SkinMode.UNIFIED ? 1 : 0) + (cfg.unifiedSlimModel ? 2 : 0);
    }

    public static class_2960 resolveTexture(HunterEntity entity, AiHuntConfig cfg) {
        if (!clientInitialized) onClientInit();
        if (unifiedDirty) ensureClientTextureUploaded();

        int epoch = currentCacheEpoch(cfg);
        if (cachedModeEpoch != epoch) {
            SKIN_TEX_CACHE.clear();
            SKIN_SLIM_CACHE.clear();
            cachedModeEpoch = epoch;
        }
        if (cfg.skinMode == AiHuntConfig.SkinMode.UNIFIED && unifiedTextureId != null) {
            return unifiedTextureId;
        }
        int eid = entity.method_5628();
        class_2960 cached = SKIN_TEX_CACHE.get(eid);
        if (cached != null) return cached;

        int seed = Math.abs(entity.getSkinSeed());
        int total = VANILLA_SKINS.size() + EXTRA_RANDOM_SKINS.size();
        class_2960 out;
        if (total == 0) {
            out = FALLBACK_TEXTURE;
        } else {
            int idx = seed % total;
            out = idx < VANILLA_SKINS.size()
                    ? VANILLA_SKINS.get(idx).comp_1626()
                    : EXTRA_RANDOM_SKINS.get(idx - VANILLA_SKINS.size()).id();
        }
        SKIN_TEX_CACHE.put(eid, out);
        return out;
    }

    public static boolean isSlim(HunterEntity entity, AiHuntConfig cfg) {
        if (!clientInitialized) onClientInit();
        if (cfg.skinMode == AiHuntConfig.SkinMode.UNIFIED) {
            return unifiedSlim || cfg.unifiedSlimModel;
        }
        int eid = entity.method_5628();
        Boolean cached = SKIN_SLIM_CACHE.get(eid);
        if (cached != null) return cached;

        int seed = Math.abs(entity.getSkinSeed());
        int total = VANILLA_SKINS.size() + EXTRA_RANDOM_SKINS.size();
        boolean slim = false;
        if (total > 0) {
            int idx = seed % total;
            slim = idx < VANILLA_SKINS.size()
                    ? VANILLA_SKINS.get(idx).comp_1629() == class_8685.class_7920.field_41122
                    : EXTRA_RANDOM_SKINS.get(idx - VANILLA_SKINS.size()).slim();
        }
        SKIN_SLIM_CACHE.put(eid, slim);
        return slim;
    }

    /** Generates an iconic tactical crimson-obsidian Hunter Squad 64x64 skin without external assets. */
    public static byte[] generateDefaultHunterPngBytes() {
        BufferedImage img = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        int bg = 0xFF1A1B22;
        int hood = 0xFF9C1B28;
        int darkRed = 0xFF6B101A;
        int armor = 0xFF282B36;
        int trim = 0xFFC82636;
        int visor = 0xFF2BF0FF;
        int skin = 0xFFD9B296;
        int boot = 0xFF101116;

        // Fill base UV boxes cleanly
        fillRect(img, 0, 0, 64, 64, 0x00000000);
        // Head (0..32, 0..16)
        fillRect(img, 0, 0, 32, 16, hood);
        // Front face (8,8,8,8)
        fillRect(img, 8, 8, 8, 8, bg);
        fillRect(img, 9, 13, 6, 3, skin);
        // Glowing cyan visor
        fillRect(img, 9, 10, 6, 2, visor);
        // Body (16..40, 16..32)
        fillRect(img, 16, 16, 24, 16, armor);
        fillRect(img, 20, 20, 8, 12, darkRed);
        fillRect(img, 23, 22, 2, 6, trim);
        fillRect(img, 20, 29, 8, 2, trim); // belt
        // Right arm (40..56, 16..32) + Left arm (32..48, 48..64)
        fillRect(img, 40, 16, 16, 16, armor);
        fillRect(img, 44, 20, 4, 3, trim);
        fillRect(img, 44, 29, 4, 3, skin);
        fillRect(img, 32, 48, 16, 16, armor);
        fillRect(img, 36, 52, 4, 3, trim);
        fillRect(img, 36, 61, 4, 3, skin);
        // Right leg (0..16, 16..32) + Left leg (16..32, 48..64)
        fillRect(img, 0, 16, 16, 16, armor);
        fillRect(img, 4, 28, 4, 4, boot);
        fillRect(img, 16, 48, 16, 16, armor);
        fillRect(img, 20, 60, 4, 4, boot);

        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            ImageIO.write(img, "PNG", out);
            return out.toByteArray();
        } catch (Throwable t) {
            return new byte[0];
        }
    }

    private static void fillRect(BufferedImage img, int x0, int y0, int w, int h, int argb) {
        for (int y = y0; y < y0 + h && y < 64; y++) {
            for (int x = x0; x < x0 + w && x < 64; x++) {
                img.setRGB(x, y, argb);
            }
        }
    }
}
