package com.aihunt.shell;

import com.mojang.brigadier.context.CommandContext;
import net.minecraft.class_1268;
import net.minecraft.class_1282;
import net.minecraft.class_1297;
import net.minecraft.class_1309;
import net.minecraft.class_1657;
import net.minecraft.class_1799;
import net.minecraft.class_1937;
import net.minecraft.class_2168;
import net.minecraft.class_2487;
import net.minecraft.class_2540;
import net.minecraft.class_2960;
import net.minecraft.class_310;
import net.minecraft.class_3222;
import net.minecraft.class_332;
import net.minecraft.class_4208;
import net.minecraft.class_437;
import net.minecraft.class_638;
import net.minecraft.server.MinecraftServer;

public interface HotEngine {
    void onHotLoaded(MinecraftServer serverIfRunning);

    void onServerStarting(MinecraftServer server);
    void onServerStarted(MinecraftServer server);
    void onServerStopping(MinecraftServer server);
    void onServerTick(MinecraftServer server);
    void onPlayerJoin(MinecraftServer server, class_3222 player);
    void onPlayerDisconnect(MinecraftServer server, class_3222 player);

    boolean onAllowLivingDeath(class_1309 entity, class_1282 source, float damageAmount);
    void onAfterLivingDeath(class_1309 entity, class_1282 source);

    void onClientInit();
    void onClientTick(class_310 client);
    void onHudRender(class_332 context, float tickDelta);

    void onReceiveC2S(MinecraftServer server, class_3222 player, class_2540 buf);
    void onReceiveS2C(class_310 client, class_2540 buf);

    int executeCommand(CommandContext<class_2168> ctx, String rawArgs);

    void tickHunter(HunterEntity hunter);
    boolean allowHunterDamage(HunterEntity hunter, class_1282 source, float amount);
    void onHunterDeath(HunterEntity hunter, class_1282 source);
    void writeHunterNbt(HunterEntity hunter, class_2487 nbt);
    void readHunterNbt(HunterEntity hunter, class_2487 nbt);

    boolean shouldShowHunterLabel(HunterEntity hunter);
    class_2960 resolveHunterSkin(HunterEntity hunter);
    boolean isHunterSkinSlim(HunterEntity hunter);

    void onUseSpawnWand(class_1937 world, class_1657 user, class_1268 hand);
    class_4208 getCompassTarget(class_638 world, class_1799 stack, net.minecraft.class_1297 entity);
    boolean isCompassActive();

    String exportSnapshot();
    void importSnapshot(String snapshot);

    class_437 createConfigScreen(class_437 parent);
    void forceCleanupOnDisable(MinecraftServer server);
}
