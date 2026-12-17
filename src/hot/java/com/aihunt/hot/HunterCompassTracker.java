package com.aihunt.hot;

import com.aihunt.shell.AiHuntBridge;
import com.aihunt.shell.HunterEntity;
import net.minecraft.class_1268;
import net.minecraft.class_1792;
import net.minecraft.class_1799;
import net.minecraft.class_238;
import net.minecraft.class_2487;
import net.minecraft.class_2561;
import net.minecraft.class_3218;
import net.minecraft.class_3222;
import net.minecraft.server.MinecraftServer;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class HunterCompassTracker {
    public static final String TAG_HUNTER_COMPASS = "AiHuntCompass";
    private static final Map<UUID, String> LAST_SENT_COMPASS = new ConcurrentHashMap<>();

    public static class_1799 createCompassStack() {
        class_1792 compassItem = AiHuntBridge.HUNTER_COMPASS != null
                ? AiHuntBridge.HUNTER_COMPASS
                : McItems.item("compass");
        class_1799 stack = new class_1799(compassItem, 1);
        stack.method_7977(class_2561.method_43470("§c猎手追踪指南针"));
        if (compassItem != AiHuntBridge.HUNTER_COMPASS) {
            stack.method_7948().method_10556(TAG_HUNTER_COMPASS, true);
        }
        return stack;
    }

    private static boolean isLegacyCompass(class_1799 stack) {
        if (stack == null || stack.method_7960()) return false;
        if (stack.method_7909() != McItems.item("compass")) return false;
        class_2487 nbt = stack.method_7969();
        return nbt != null && nbt.method_10577(TAG_HUNTER_COMPASS);
    }

    public static boolean isHunterCompass(class_1799 stack) {
        if (stack == null || stack.method_7960()) return false;
        if (AiHuntBridge.HUNTER_COMPASS != null && stack.method_7909() == AiHuntBridge.HUNTER_COMPASS) {
            return true;
        }
        return isLegacyCompass(stack);
    }

    public static boolean playerHasCompass(class_3222 player) {
        var inv = player.method_31548();
        for (int i = 0; i < inv.method_5439(); i++) {
            if (isHunterCompass(inv.method_5438(i))) return true;
        }
        return false;
    }

    public static void giveCompass(class_3222 player, boolean onlyIfMissing) {
        if (player == null) return;
        upgradeLegacyCompasses(player);
        if (onlyIfMissing && playerHasCompass(player)) return;
        player.method_7270(createCompassStack());
        player.method_7353(class_2561.method_43470("§a已领取 [猎手追踪指南针]：拿在主手或副手即可指向最近同屏 AI 并显示距离与数量！"), false);
    }

    public static void giveCompassAll(MinecraftServer server, boolean onlyIfMissing) {
        if (server == null || server.method_3760() == null) return;
        for (class_3222 p : server.method_3760().method_14571()) {
            if (!p.method_7325()) {
                giveCompass(p, onlyIfMissing);
            }
        }
    }

    public static void clearPlayerCache(UUID playerUuid) {
        if (playerUuid != null) {
            LAST_SENT_COMPASS.remove(playerUuid);
        }
    }

    private static void upgradeLegacyCompasses(class_3222 player) {
        if (AiHuntBridge.HUNTER_COMPASS == null) return;
        var inv = player.method_31548();
        for (int i = 0; i < inv.method_5439(); i++) {
            class_1799 st = inv.method_5438(i);
            if (isLegacyCompass(st)) {
                inv.method_5447(i, createCompassStack());
            }
        }
    }

    public static void resetSyncCache() {
        LAST_SENT_COMPASS.clear();
    }

    public static void tickCompasses(MinecraftServer server, AiHuntConfig cfg, long tick) {
        if (server == null || tick % 5 != 0) return;

        double searchR = cfg.activationRadius + 32.0;
        for (class_3222 player : server.method_3760().method_14571()) {
            upgradeLegacyCompasses(player);

            boolean holdingMain = isHunterCompass(player.method_5998(class_1268.field_5808));
            boolean holdingOff = isHunterCompass(player.method_5998(class_1268.field_5810));
            boolean hasAny = holdingMain || holdingOff || playerHasCompass(player);
            if (!hasAny) {
                if (LAST_SENT_COMPASS.remove(player.method_5667()) != null) {
                    HotEngineImpl.sendCompassToPlayer(player, false, "minecraft:overworld", 0, 0, 0);
                }
                continue;
            }

            if (!(player.method_37908() instanceof class_3218 sw)) continue;
            class_238 box = new class_238(
                    player.method_23317() - searchR, sw.method_31607(), player.method_23321() - searchR,
                    player.method_23317() + searchR, sw.method_31607() + sw.method_31605(), player.method_23321() + searchR
            );
            List<HunterEntity> activeInScreen = sw.method_18023(AiHuntBridge.HUNTER_TYPE, box, HunterEntity::method_5805);

            HunterEntity nearest = null;
            double bestDistSq = Double.MAX_VALUE;
            for (HunterEntity h : activeInScreen) {
                double d2 = player.method_5858(h);
                if (d2 < bestDistSq) {
                    bestDistSq = d2;
                    nearest = h;
                }
            }

            int count = activeInScreen.size();
            boolean active = nearest != null && count > 0;
            String dimId = sw.method_27983().method_29177().toString();
            int nx = active ? (int) Math.floor(nearest.method_23317()) : 0;
            int ny = active ? (int) Math.floor(nearest.method_23318()) : 0;
            int nz = active ? (int) Math.floor(nearest.method_23321()) : 0;

            String syncKey = active ? ("1|" + dimId + "|" + nx + "|" + ny + "|" + nz) : "0";
            String prev = LAST_SENT_COMPASS.get(player.method_5667());
            if (!syncKey.equals(prev) || tick % 20 == 0) {
                LAST_SENT_COMPASS.put(player.method_5667(), syncKey);
                HotEngineImpl.sendCompassToPlayer(player, active, dimId, nx, ny, nz);
            }

            if (holdingMain || holdingOff) {
                if (!active) {
                    player.method_7353(class_2561.method_43470("§7[指南针未运作] §f同屏内暂无 AI §8(§70§8)"), true);
                } else {
                    double dist = Math.sqrt(bestDistSq);
                    player.method_7353(class_2561.method_43470(
                            String.format("§c[猎手指南针] §f最近 AI: §e%.1f 格 §8| §f同屏 AI 数: §a%d", dist, count)
                    ), true);
                }
            }
        }
    }
}
