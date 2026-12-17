package com.aihunt.shell;

import com.mojang.brigadier.context.CommandContext;
import net.minecraft.class_1268;
import net.minecraft.class_1282;
import net.minecraft.class_1297;
import net.minecraft.class_1299;
import net.minecraft.class_1309;
import net.minecraft.class_1657;
import net.minecraft.class_1792;
import net.minecraft.class_1799;
import net.minecraft.class_1937;
import net.minecraft.class_2168;
import net.minecraft.class_2487;
import net.minecraft.class_2540;
import net.minecraft.class_2561;
import net.minecraft.class_2960;
import net.minecraft.class_304;
import net.minecraft.class_310;
import net.minecraft.class_3222;
import net.minecraft.class_332;
import net.minecraft.class_4208;
import net.minecraft.class_638;
import net.minecraft.server.MinecraftServer;

public final class AiHuntBridge {
    public static final String MOD_ID = "mc_1000ai_hunt";
    public static final class_2960 PACKET_C2S = new class_2960(MOD_ID, "c2s");
    public static final class_2960 PACKET_S2C = new class_2960(MOD_ID, "s2c");

    public static class_1299<HunterEntity> HUNTER_TYPE;
    public static class_1792 SPAWN_WAND;
    public static class_1792 HUNTER_COMPASS;

    public static class_304 KEY_MENU;
    public static class_304 KEY_REVIVE;
    public static class_304 KEY_TOGGLE_FREEZE;

    public static volatile MinecraftServer SERVER;
    private static volatile HotEngine ENGINE = new NoOpEngine();

    public static HotEngine engine() {
        return ENGINE;
    }

    public static void setEngine(HotEngine next) {
        ENGINE = next != null ? next : new NoOpEngine();
    }

    private static final class NoOpEngine implements HotEngine {
        @Override public void onHotLoaded(MinecraftServer s) {}
        @Override public void onServerStarting(MinecraftServer s) {}
        @Override public void onServerStarted(MinecraftServer s) {}
        @Override public void onServerStopping(MinecraftServer s) {}
        @Override public void onServerTick(MinecraftServer s) {}
        @Override public void onPlayerJoin(MinecraftServer s, class_3222 p) {}
        @Override public void onPlayerDisconnect(MinecraftServer s, class_3222 p) {}
        @Override public boolean onAllowLivingDeath(class_1309 e, class_1282 s, float a) { return true; }
        @Override public void onAfterLivingDeath(class_1309 e, class_1282 s) {}
        @Override public void onClientInit() {}
        @Override public void onClientTick(class_310 c) {}
        @Override public void onHudRender(class_332 ctx, float td) {}
        @Override public void onReceiveC2S(MinecraftServer s, class_3222 p, class_2540 b) {}
        @Override public void onReceiveS2C(class_310 c, class_2540 b) {}
        @Override
        public int executeCommand(CommandContext<class_2168> ctx, String rawArgs) {
            ctx.getSource().method_9213(class_2561.method_43470("[1000AI] hot.jar not loaded yet."));
            return 0;
        }
        @Override public void tickHunter(HunterEntity h) {}
        @Override public boolean allowHunterDamage(HunterEntity h, class_1282 s, float a) { return true; }
        @Override public void onHunterDeath(HunterEntity h, class_1282 s) {}
        @Override public void writeHunterNbt(HunterEntity h, class_2487 n) {}
        @Override public void readHunterNbt(HunterEntity h, class_2487 n) {}
        @Override public boolean shouldShowHunterLabel(HunterEntity h) { return false; }
        @Override public class_2960 resolveHunterSkin(HunterEntity h) { return new class_2960("minecraft", "textures/entity/player/wide/steve.png"); }
        @Override public boolean isHunterSkinSlim(HunterEntity h) { return false; }
        @Override public void onUseSpawnWand(class_1937 w, class_1657 u, class_1268 h) {}
        @Override public class_4208 getCompassTarget(class_638 world, class_1799 stack, class_1297 entity) { return null; }
        @Override public boolean isCompassActive() { return false; }
        @Override public String exportSnapshot() { return ""; }
        @Override public void importSnapshot(String s) {}
        @Override public net.minecraft.class_437 createConfigScreen(net.minecraft.class_437 parent) { return null; }
        @Override public void forceCleanupOnDisable(MinecraftServer server) {}
    }
}
