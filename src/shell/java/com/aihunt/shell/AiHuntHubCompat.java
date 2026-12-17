package com.aihunt.shell;

import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.class_1799;
import net.minecraft.class_2378;
import net.minecraft.class_2561;
import net.minecraft.class_2960;
import net.minecraft.class_7923;
import net.minecraft.server.MinecraftServer;

import java.util.List;
import java.util.function.Supplier;

public final class AiHuntHubCompat {
    private static final boolean HUB_LOADED = FabricLoader.getInstance().isModLoaded("cnhub");
    private static volatile boolean standaloneEnabled = true;

    private AiHuntHubCompat() {}

    public static boolean isHubLoaded() { return HUB_LOADED; }

    public static boolean isEnabled(String modId) {
        return HUB_LOADED ? AiHuntHubRealBridge.isEnabled(modId) : standaloneEnabled;
    }

    public static void setEnabled(String modId, boolean enabled, MinecraftServer server, boolean broadcast) {
        standaloneEnabled = enabled;
        if (HUB_LOADED) {
            AiHuntHubRealBridge.setEnabled(modId, enabled, server, broadcast);
        } else if (!enabled && server != null) {
            AiHuntBridge.engine().forceCleanupOnDisable(server);
        }
    }

    public static void registerMain(Supplier<List<class_1799>> items) {
        if (HUB_LOADED) {
            AiHuntHubRealBridge.registerMain(items);
        } else {
            class_2378.method_10230(
                    class_7923.field_44687,
                    new class_2960(AiHuntBridge.MOD_ID, "main"),
                    FabricItemGroup.builder()
                            .method_47321(class_2561.method_43470("1000 AI 猎人追杀"))
                            .method_47320(() -> new class_1799(AiHuntBridge.SPAWN_WAND))
                            .method_47317((displayCtx, entries) -> {
                                for (class_1799 stack : items.get()) {
                                    entries.method_45420(stack);
                                }
                            })
                            .method_47324()
            );
        }
    }

    public static void registerClient() {
        if (HUB_LOADED) {
            AiHuntHubRealBridge.registerClient();
        }
    }
}
