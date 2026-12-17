package com.aihunt.hot;

import com.aihunt.shell.AiHuntAgent;
import com.aihunt.shell.AiHuntBridge;
import com.aihunt.shell.HotEngine;
import com.aihunt.shell.HunterEntity;
import com.google.gson.Gson;
import com.mojang.brigadier.context.CommandContext;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.class_1268;
import net.minecraft.class_1282;
import net.minecraft.class_1297;
import net.minecraft.class_1309;
import net.minecraft.class_1657;
import net.minecraft.class_1799;
import net.minecraft.class_1937;
import net.minecraft.class_2168;
import net.minecraft.class_2338;
import net.minecraft.class_2487;
import net.minecraft.class_2540;
import net.minecraft.class_2561;
import net.minecraft.class_2960;
import net.minecraft.class_310;
import net.minecraft.class_3218;
import net.minecraft.class_3222;
import net.minecraft.class_332;
import net.minecraft.class_4208;
import net.minecraft.class_5321;
import net.minecraft.class_638;
import net.minecraft.class_7924;
import net.minecraft.server.MinecraftServer;

import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class HotEngineImpl implements HotEngine {
    private static final byte OP_SYNC_STATE = 1;
    private static final byte OP_SYNC_UNIFIED_SKIN = 2;
    private static final byte OP_OPEN_MENU = 3;
    private static final byte OP_SYNC_COMPASS = 4;

    private static final byte C2S_SET_CONFIG = 10;
    private static final byte C2S_SIMPLE_ACTION = 11;
    private static final byte C2S_UPLOAD_SKIN = 12;

    private static final Gson GSON = new Gson();

    private AiHuntConfig serverConfig = AiHuntConfig.load();
    private AiHuntConfig clientConfig = AiHuntConfig.load();

    private final SwarmBlackboard blackboard = new SwarmBlackboard();
    private final VirtualHunterPool pool = new VirtualHunterPool();
    private final ChallengeManager challenge = new ChallengeManager();

    private long serverTicks = 0;
    private long lastLocalConfigEditMs = 0;
    private long loadedHotMtime = readHotJarMtime();
    private long lastWatchCheckMs = 0;
    private boolean autoReloadTriggered = false;

    private static long readHotJarMtime() {
        try {
            java.nio.file.Path p = AiHuntConfig.configDir().resolve("hot.jar");
            if (java.nio.file.Files.isRegularFile(p)) {
                return java.nio.file.Files.getLastModifiedTime(p).toMillis();
            }
        } catch (Throwable ignored) {
        }
        return 0L;
    }

    private void checkAutoHotReload() {
        if (autoReloadTriggered) return;
        long now = System.currentTimeMillis();
        if (now - lastWatchCheckMs < 1500) return;
        lastWatchCheckMs = now;
        long mtime = readHotJarMtime();
        if (mtime > loadedHotMtime && now - mtime > 350) {
            autoReloadTriggered = true;
            MinecraftServer srv = AiHuntBridge.SERVER;
            Runnable task = () -> {
                boolean ok = AiHuntAgent.loadFromPathOrDefault(null);
                if (ok && srv != null) {
                    ChallengeManager.broadcast(srv, "§a[1000 AI] 检测到新版 hot.jar，已自动完成热更新！");
                }
            };
            if (srv != null) {
                srv.execute(task);
            } else if (class_310.method_1551() != null) {
                class_310.method_1551().execute(task);
            }
        }
    }

    // Client-synced HUD fields
    public volatile int clientTotalAi = 0;
    public volatile int clientAliveAi = 0;
    public volatile int clientActiveEntities = 0;
    public volatile int clientDownedCount = 0;
    public volatile int clientReviveCharges = 0;
    public volatile int clientKillProgress = 0;
    public volatile int clientSpawnPointsCount = 0;
    public volatile boolean clientHasTarget = true;
    public volatile String clientMatchState = "IDLE";
    private final Map<UUID, PrevPlayerDimPos> prevPlayerDimPos = new HashMap<>();

    private record PrevPlayerDimPos(class_5321<class_1937> dimension, class_2338 pos) {}

    public volatile boolean clientCompassActive = false;
    public volatile class_4208 clientCompassPos = null;

    private static final class SnapshotState {
        String configJson;
        String skinBase64;
        boolean skinSlim;
    }

    @Override
    public void onHotLoaded(MinecraftServer serverIfRunning) {
        SkinManager.initServerDefaults();
        if (serverIfRunning != null) {
            broadcastState(serverIfRunning);
        }
    }

    @Override
    public void onServerStarting(MinecraftServer server) {
        serverConfig = AiHuntConfig.load();
        SkinManager.initServerDefaults();
        blackboard.clear();
        prevPlayerDimPos.clear();
        pool.clearAll(server);
        challenge.resetMatchState(false, serverConfig.freezeAi);
        serverTicks = 0;
    }

    @Override
    public void onServerStarted(MinecraftServer server) {
        broadcastState(server);
    }

    @Override
    public void onServerStopping(MinecraftServer server) {
        serverConfig.save();
        prevPlayerDimPos.clear();
        pool.clearAll(server);
    }

    @Override
    public void onServerTick(MinecraftServer server) {
        serverTicks++;
        checkAutoHotReload();
        cleanupMlgWater(server, false);
        blackboard.pruneReservations(serverTicks);
        pool.tickPool(server, blackboard, serverConfig, challenge, serverTicks);
        challenge.tickChallenge(server, pool, serverConfig);
        HunterCompassTracker.tickCompasses(server, serverConfig, serverTicks);

        // Track every player dimension transition immediately on the exact tick it occurs & scan nearby portals
        for (class_3222 p : server.method_3760().method_14571()) {
            if (!p.method_7325() && (serverConfig.targetCreativePlayers || !p.method_7337())
                    && p.method_5805() && !challenge.downedPlayers.contains(p.method_5667())) {
                class_1937 w = p.method_37908();
                class_5321<class_1937> currDim = w.method_27983();
                class_2338 currPos = p.method_24515();
                PrevPlayerDimPos prev = prevPlayerDimPos.get(p.method_5667());
                if (prev != null && !prev.dimension().equals(currDim)) {
                    class_3218 prevWorld = server.method_3847(prev.dimension());
                    class_2338 foundEntry = prevWorld != null ? DimensionChaser.findNearbyPortal(prevWorld, prev.pos(), 12) : null;
                    class_2338 entryPos = foundEntry != null ? foundEntry : prev.pos();
                    class_3218 currWorld = (w instanceof class_3218 sw) ? sw : null;
                    class_2338 foundExit = currWorld != null ? DimensionChaser.findNearbyPortal(currWorld, currPos, 12) : null;
                    class_2338 exitPos = foundExit != null ? foundExit : currPos;
                    blackboard.reportPortalTransition(prev.dimension(), entryPos, currDim, exitPos, serverTicks);
                    if (currWorld != null && McItems.blockId(currWorld.method_8320(exitPos).method_26204()).equals("nether_portal")) {
                        if (blackboard.getPortal(currDim, prev.dimension()) == null) {
                            blackboard.reportPortalTransition(currDim, exitPos, prev.dimension(), entryPos, serverTicks);
                        }
                    }
                }
                prevPlayerDimPos.put(p.method_5667(), new PrevPlayerDimPos(currDim, currPos.method_10062()));
                if (serverTicks % 5 == 0) {
                    blackboard.reportPlayerSighting(currDim, p.method_5667(), p.method_23317(), p.method_23318(), p.method_23321(), serverTicks);
                    class_5321Helper.recordPlayerPortals(w, p, blackboard, serverTicks);
                }
            }
        }
        if (serverTicks % 20 == 0) {
            broadcastState(server);
        }
    }

    @Override
    public void onPlayerJoin(MinecraftServer server, class_3222 player) {
        HunterCompassTracker.clearPlayerCache(player.method_5667());
        sendStateToPlayer(player);
        sendUnifiedSkinToPlayer(player, SkinManager.getUnifiedSkinBytes(), serverConfig.unifiedSlimModel);
        if (pool.getRemainingAliveCount() > 0 && !player.method_7325()) {
            HunterCompassTracker.giveCompass(player, true);
        }
    }

    @Override
    public void onPlayerDisconnect(MinecraftServer server, class_3222 player) {
        HunterCompassTracker.clearPlayerCache(player.method_5667());
        blackboard.removePlayerSighting(player.method_5667());
        challenge.downedPlayers.remove(player.method_5667());
        prevPlayerDimPos.remove(player.method_5667());
    }

    @Override
    public boolean onAllowLivingDeath(class_1309 entity, class_1282 source, float damageAmount) {
        MinecraftServer srv = AiHuntBridge.SERVER;
        if (srv == null) return true;
        return challenge.handleLivingAllowDeath(srv, entity, source, serverConfig);
    }

    @Override
    public void onAfterLivingDeath(class_1309 entity, class_1282 source) {
        MinecraftServer srv = AiHuntBridge.SERVER;
        if (srv == null) return;
        challenge.handleAfterDeath(srv, entity, serverConfig);
        broadcastState(srv);
    }

    @Override
    public void onClientInit() {
        SkinManager.onClientInit();
    }

    private boolean prevFallbackReviveDown = false;

    @Override
    public void onClientTick(class_310 client) {
        SkinManager.ensureClientTextureUploaded();
        if (AiHuntBridge.SERVER == null) {
            checkAutoHotReload();
        }
        if (client == null || client.field_1724 == null) return;

        while (AiHuntBridge.KEY_MENU != null && AiHuntBridge.KEY_MENU.method_1436()) {
            if (client.field_1755 instanceof AiHuntMenuScreen) {
                client.method_1507(null);
            } else {
                client.method_1507(new AiHuntMenuScreen(this));
            }
        }
        boolean revivedThisTick = false;
        while (AiHuntBridge.KEY_REVIVE != null && AiHuntBridge.KEY_REVIVE.method_1436()) {
            sendSimpleAction("revive_now");
            revivedThisTick = true;
        }
        // Fallback edge-trigger on F7 when a teammate is downed (bypasses old options.txt R conflicts live via hot.jar)
        boolean f7Down = client.field_1755 == null && client.method_22683() != null
                && org.lwjgl.glfw.GLFW.glfwGetKey(client.method_22683().method_4490(), org.lwjgl.glfw.GLFW.GLFW_KEY_F7) == org.lwjgl.glfw.GLFW.GLFW_PRESS;
        if (f7Down && !prevFallbackReviveDown && !revivedThisTick && clientDownedCount > 0) {
            sendSimpleAction("revive_now");
        }
        prevFallbackReviveDown = f7Down;
        while (AiHuntBridge.KEY_TOGGLE_FREEZE != null && AiHuntBridge.KEY_TOGGLE_FREEZE.method_1436()) {
            clientConfig.freezeAi = !clientConfig.freezeAi;
            sendConfigUpdate(clientConfig);
        }
    }

    @Override
    public void onHudRender(class_332 context, float tickDelta) {
        AiHuntHud.render(context, tickDelta, this);
    }

    @Override
    public void onReceiveC2S(MinecraftServer server, class_3222 player, class_2540 buf) {
        byte op = buf.readByte();
        if (op == C2S_SET_CONFIG) {
            String json = buf.method_19772();
            server.execute(() -> {
                serverConfig = AiHuntConfig.fromJson(json);
                serverConfig.save();
                broadcastState(server);
            });
        } else if (op == C2S_SIMPLE_ACTION) {
            String action = buf.method_19772();
            server.execute(() -> handleServerAction(server, player, action));
        } else if (op == C2S_UPLOAD_SKIN) {
            boolean slim = buf.readBoolean();
            int len = buf.readInt();
            if (len <= 0 || len > 2 * 1024 * 1024) return;
            byte[] png = new byte[len];
            buf.readBytes(png);
            server.execute(() -> {
                if (SkinManager.isValidSkinPng(png)) {
                    SkinManager.applyUnifiedSkinBytes(png, slim);
                    serverConfig.skinMode = AiHuntConfig.SkinMode.UNIFIED;
                    serverConfig.unifiedSlimModel = slim;
                    serverConfig.save();
                    for (class_3222 p : server.method_3760().method_14571()) {
                        sendUnifiedSkinToPlayer(p, png, slim);
                    }
                    broadcastState(server);
                    ChallengeManager.broadcast(server, "§a[1000 AI] §b" + player.method_5477().getString() + " §f更新并同步了统一猎手皮肤！");
                }
            });
        }
    }

    @Override
    public void onReceiveS2C(class_310 client, class_2540 buf) {
        byte op = buf.readByte();
        if (op == OP_SYNC_STATE) {
            String json = buf.method_19772();
            int tot = buf.readInt();
            int alive = buf.readInt();
            int active = buf.readInt();
            int downed = buf.readInt();
            int charges = buf.readInt();
            int kProg = buf.readInt();
            int spCount = buf.readInt();
            boolean hasTgt = buf.readBoolean();
            String mState = buf.method_19772();
            client.execute(() -> {
                if (System.currentTimeMillis() - lastLocalConfigEditMs > 350) {
                    clientConfig = AiHuntConfig.fromJson(json);
                }
                clientTotalAi = tot;
                clientAliveAi = alive;
                clientActiveEntities = active;
                clientDownedCount = downed;
                clientReviveCharges = charges;
                clientKillProgress = kProg;
                clientSpawnPointsCount = spCount;
                clientHasTarget = hasTgt;
                clientMatchState = mState;
                if (client.field_1755 instanceof AiHuntMenuScreen menu) {
                    menu.updateButtonLabels();
                }
            });
        } else if (op == OP_SYNC_UNIFIED_SKIN) {
            boolean slim = buf.readBoolean();
            int len = buf.readInt();
            if (len <= 0 || len > 2 * 1024 * 1024) return;
            byte[] png = new byte[len];
            buf.readBytes(png);
            client.execute(() -> SkinManager.applyUnifiedSkinBytes(png, slim));
        } else if (op == OP_OPEN_MENU) {
            client.execute(() -> client.method_1507(new AiHuntMenuScreen(this)));
        } else if (op == OP_SYNC_COMPASS) {
            boolean cActive = buf.readBoolean();
            String dimId = buf.method_19772();
            int x = buf.readInt();
            int y = buf.readInt();
            int z = buf.readInt();
            client.execute(() -> {
                clientCompassActive = cActive;
                if (cActive && dimId != null && !dimId.isEmpty()) {
                    class_2960 dimRl = class_2960.method_12829(dimId);
                    if (dimRl != null) {
                        clientCompassPos = class_4208.method_19443(
                                class_5321.method_29179(class_7924.field_41223, dimRl),
                                new class_2338(x, y, z)
                        );
                        return;
                    }
                }
                clientCompassPos = null;
            });
        }
    }

    private void cleanupMlgWater(MinecraftServer server, boolean forceAll) {
        var list = forceAll ? blackboard.popAllMlgWater() : blackboard.popExpiredMlgWater(serverTicks);
        if (list.isEmpty()) return;
        for (var entry : list) {
            net.minecraft.class_3218 sw = server.method_3847(entry.dimension());
            if (sw != null) {
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        class_2338 p = entry.pos().method_10069(dx, 0, dz);
                        if (sw.method_8320(p).method_26204() == McItems.WATER) {
                            sw.method_8652(p, McItems.AIR.method_9564(), 3);
                        }
                    }
                }
            }
            VirtualHunterRecord rec = pool.getByHunterId(entry.hunterId());
            if (rec != null && rec.alive && rec.inventory.hasEmptyBucket()) {
                rec.inventory.replaceFirst("bucket", McItems.stack("water_bucket", 1));
                rec.mlgWaterPos = null;
            }
        }
    }

    private void handleServerAction(MinecraftServer server, class_3222 player, String action) {
        switch (action) {
            case "give_wand" -> {
                player.method_7270(new class_1799(AiHuntBridge.SPAWN_WAND, 1));
                player.method_7353(class_2561.method_43470("§a已领取 [AI 刷怪魔杖]：右键添加出生点，Shift+右键撤销！"), false);
            }
            case "give_compass" -> {
                HunterCompassTracker.giveCompass(player, false);
                for (class_3222 other : server.method_3760().method_14571()) {
                    if (other != player && !other.method_7325()) {
                        HunterCompassTracker.giveCompass(other, true);
                    }
                }
            }
            case "spawn_now" -> {
                int spawned = pool.spawnSquad(server, player, serverConfig, serverConfig.targetAiCount);
                challenge.resetMatchState(spawned > 0, serverConfig.freezeAi);
                pool.assignTargetsBalanced(server, challenge, serverConfig, serverTicks);
                HunterCompassTracker.giveCompassAll(server, true);
                ChallengeManager.broadcast(server, "§e[1000 AI] §f已部署 §c" + spawned + " §f名高智商 AI 猎手！(同屏实体上限: "
                        + serverConfig.maxActiveEntities + "，" + (serverConfig.freezeAi ? "§e当前冻结就位，按 K 开始" : "§c已开始追杀!") + ")");
                broadcastState(server);
            }
            case "clear_all", "quit_challenge" -> {
                cleanupMlgWater(server, true);
                pool.clearAll(server);
                blackboard.clear();
                challenge.restoreDownedPlayers(server);
                challenge.resetMatchState(false, serverConfig.freezeAi);
                ChallengeManager.broadcast(server, "§7[1000 AI] 已退出当前挑战并清空所有 AI（已恢复旁观队友为生存模式）。");
                broadcastState(server);
            }
            case "revive_now" -> {
                challenge.tryReviveTeammate(server, player);
                broadcastState(server);
            }
        }
    }

    @Override
    public int executeCommand(CommandContext<class_2168> ctx, String rawArgs) {
        class_2168 src = ctx.getSource();
        MinecraftServer server = src.method_9211();
        class_3222 player = null;
        try {
            player = src.method_9207();
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException ignored) {
        }
        String trimmed = rawArgs == null ? "menu" : rawArgs.trim();
        String[] parts = trimmed.split("\\s+");
        String cmd = parts[0].toLowerCase();

        switch (cmd) {
            case "menu" -> {
                if (player != null) {
                    class_2540 b = PacketByteBufs.create();
                    b.writeByte(OP_OPEN_MENU);
                    ServerPlayNetworking.send(player, AiHuntBridge.PACKET_S2C, b);
                }
                return 1;
            }
            case "wand" -> {
                if (player != null) handleServerAction(server, player, "give_wand");
                return 1;
            }
            case "compass" -> {
                if (parts.length >= 2 && "all".equalsIgnoreCase(parts[1])) {
                    HunterCompassTracker.giveCompassAll(server, true);
                } else if (player != null) {
                    handleServerAction(server, player, "give_compass");
                }
                return 1;
            }
            case "count" -> {
                if (parts.length >= 2) {
                    try {
                        serverConfig.targetAiCount = Integer.parseInt(parts[1]);
                        serverConfig.clamp();
                        serverConfig.save();
                        src.method_9213(class_2561.method_43470("§aAI 总人数已设置为: " + serverConfig.targetAiCount));
                        broadcastState(server);
                    } catch (NumberFormatException ignored) {
                    }
                }
                return 1;
            }
            case "activecap" -> {
                if (parts.length >= 2) {
                    try {
                        serverConfig.maxActiveEntities = Integer.parseInt(parts[1]);
                        serverConfig.clamp();
                        serverConfig.save();
                        src.method_9213(class_2561.method_43470("§a同屏最大活跃实体数已设置为: " + serverConfig.maxActiveEntities));
                        broadcastState(server);
                    } catch (NumberFormatException ignored) {
                    }
                }
                return 1;
            }
            case "spawn" -> {
                if (parts.length >= 2) {
                    try {
                        serverConfig.targetAiCount = Integer.parseInt(parts[1]);
                        serverConfig.clamp();
                    } catch (NumberFormatException ignored) {
                    }
                }
                handleServerAction(server, player, "spawn_now");
                return 1;
            }
            case "start" -> {
                serverConfig.freezeAi = false;
                serverConfig.save();
                if (pool.getTotalSpawnedCount() == 0) {
                    handleServerAction(server, player, "spawn_now");
                }
                ChallengeManager.broadcast(server, "§c§l[1000 AI 追杀开始!] 全军出击！");
                broadcastState(server);
                return 1;
            }
            case "pause", "freeze" -> {
                serverConfig.freezeAi = true;
                serverConfig.save();
                ChallengeManager.broadcast(server, "§e[1000 AI] 已冻结所有 AI 行动。");
                broadcastState(server);
                return 1;
            }
            case "clear", "quit", "stop" -> {
                handleServerAction(server, player, "quit_challenge");
                return 1;
            }
            case "revive" -> {
                if (player != null) challenge.tryReviveTeammate(server, player);
                broadcastState(server);
                return 1;
            }
            case "skin" -> {
                if (parts.length >= 2) {
                    if ("unified".equalsIgnoreCase(parts[1])) {
                        serverConfig.skinMode = AiHuntConfig.SkinMode.UNIFIED;
                    } else {
                        serverConfig.skinMode = AiHuntConfig.SkinMode.RANDOM;
                    }
                    serverConfig.save();
                    broadcastState(server);
                    src.method_9213(class_2561.method_43470("§a皮肤模式已切换为: " + serverConfig.skinMode));
                }
                return 1;
            }
            case "ff" -> {
                serverConfig.friendlyFire = !serverConfig.friendlyFire;
                serverConfig.save();
                broadcastState(server);
                src.method_9213(class_2561.method_43470("§aAI 互伤: " + serverConfig.friendlyFire));
                return 1;
            }
            case "hideui" -> {
                serverConfig.hideAllUi = !serverConfig.hideAllUi;
                serverConfig.save();
                broadcastState(server);
                return 1;
            }
            case "reload" -> {
                boolean ok = AiHuntAgent.loadFromPathOrDefault(null);
                src.method_9213(class_2561.method_43470(ok ? "§a热重载 hot.jar 成功！" : "§c热重载失败，请查看控制台"));
                return ok ? 1 : 0;
            }
            default -> {
                src.method_9213(class_2561.method_43470("§e/ai [menu|wand|compass|count <n>|activecap <n>|spawn [n]|start|freeze|clear|revive|skin <random|unified>|ff|hideui|reload]"));
                return 1;
            }
        }
    }

    @Override
    public void tickHunter(HunterEntity hunter) {
        MinecraftServer srv = AiHuntBridge.SERVER;
        if (srv == null || hunter.method_37908().method_8608()) return;
        VirtualHunterRecord rec = pool.resolveOrDiscardEntity(hunter);
        if (rec == null) return;
        VeteranSkillExecutor.tickActiveHunter(srv, pool, hunter, rec, blackboard, serverConfig, challenge, serverTicks);
    }

    @Override
    public boolean allowHunterDamage(HunterEntity hunter, class_1282 source, float amount) {
        if (source.method_49708(net.minecraft.class_8111.field_42340)
                || source.method_49708(net.minecraft.class_8111.field_42341)) {
            return false; // Immune to block suffocation (in_wall) & entity cramming
        }
        class_1297 attacker = source.method_5529();
        if (!serverConfig.friendlyFire && attacker instanceof HunterEntity) {
            return false;
        }
        VirtualHunterRecord rec = pool.getByEntity(hunter);
        if (rec != null && attacker instanceof class_3222 player) {
            rec.retaliateUntilTick = serverTicks + 160L;
            rec.retaliateTargetUuid = player.method_5667();
            if (rec.currentTaskPos != null) {
                blackboard.releaseReservation(rec.currentTaskPos.method_10063(), rec.hunterId);
                blackboard.releaseReservation(SwarmBlackboard.treeClusterKey(rec.currentTaskPos), rec.hunterId);
                rec.currentTaskPos = null;
                rec.breakTicks = 0;
                hunter.method_5942().method_6340();
            }
            rec.cachedGoal = HtnGoalPlanner.GoalType.HUNT_PLAYER;
        }
        // Shield frontal block mitigation
        if ((hunter.getActionFlags() & HunterEntity.FLAG_BLOCKING) != 0 && amount < 15.0f) {
            hunter.setActionFlags(hunter.getActionFlags() & ~HunterEntity.FLAG_BLOCKING);
            if (rec != null) rec.blockCooldown = 40;
            return false;
        }
        return true;
    }

    @Override
    public void onHunterDeath(HunterEntity hunter, class_1282 source) {
        pool.onHunterKilled(hunter);
    }

    @Override
    public void writeHunterNbt(HunterEntity hunter, class_2487 nbt) {
        nbt.method_10569("AiMatchEpoch", pool.getEntityEpoch(hunter.method_5667()));
    }

    @Override
    public void readHunterNbt(HunterEntity hunter, class_2487 nbt) {
        if (nbt.method_10545("AiMatchEpoch")) {
            pool.setEntityEpoch(hunter.method_5667(), nbt.method_10550("AiMatchEpoch"));
        } else {
            pool.setEntityEpoch(hunter.method_5667(), 0);
        }
    }

    @Override
    public boolean shouldShowHunterLabel(HunterEntity hunter) {
        if (!clientConfig.showNearNametags || clientConfig.hideAllUi) return false;
        class_310 mc = class_310.method_1551();
        if (mc == null || mc.field_1724 == null) return false;
        double maxSq = clientConfig.nametagDistance * clientConfig.nametagDistance;
        return mc.field_1724.method_5858(hunter) <= maxSq;
    }

    @Override
    public class_2960 resolveHunterSkin(HunterEntity hunter) {
        return SkinManager.resolveTexture(hunter, clientConfig);
    }

    @Override
    public boolean isHunterSkinSlim(HunterEntity hunter) {
        return SkinManager.isSlim(hunter, clientConfig);
    }

    @Override
    public void onUseSpawnWand(class_1937 world, class_1657 user, class_1268 hand) {
        if (world.method_8608()) return;
        if (user.method_5715()) {
            boolean removed = pool.removeLastSpawnPoint();
            user.method_7353(class_2561.method_43470(
                    removed ? "§e[刷怪魔杖] 已撤销最后一个刷新点 (剩余: " + pool.getSpawnPoints().size() + ")"
                            : "§7[刷怪魔杖] 当前没有可撤销的刷新点。"), false);
        } else {
            pool.addSpawnPoint(world.method_27983(), user.method_23317(), user.method_23318(), user.method_23321());
            user.method_7353(class_2561.method_43470(
                    String.format("§a[刷怪魔杖] 已添加刷新点 #%d (%.1f, %.1f, %.1f)",
                            pool.getSpawnPoints().size(), user.method_23317(), user.method_23318(), user.method_23321())), false);
        }
        if (AiHuntBridge.SERVER != null) {
            broadcastState(AiHuntBridge.SERVER);
        }
    }

    @Override
    public String exportSnapshot() {
        SnapshotState s = new SnapshotState();
        s.configJson = serverConfig.toJson();
        s.skinBase64 = Base64.getEncoder().encodeToString(SkinManager.getUnifiedSkinBytes());
        s.skinSlim = serverConfig.unifiedSlimModel;
        return GSON.toJson(s);
    }

    @Override
    public void importSnapshot(String snapshot) {
        try {
            SnapshotState s = GSON.fromJson(snapshot, SnapshotState.class);
            if (s != null) {
                if (s.configJson != null) {
                    serverConfig = AiHuntConfig.fromJson(s.configJson);
                    clientConfig = AiHuntConfig.fromJson(s.configJson);
                }
                if (s.skinBase64 != null && !s.skinBase64.isEmpty()) {
                    byte[] bytes = Base64.getDecoder().decode(s.skinBase64);
                    SkinManager.applyUnifiedSkinBytes(bytes, s.skinSlim);
                }
            }
        } catch (Throwable t) {
            t.printStackTrace();
        }
    }

    // ---- Networking Helpers ----

    public AiHuntConfig getClientConfig() {
        return clientConfig;
    }

    public void sendConfigUpdate(AiHuntConfig cfg) {
        this.lastLocalConfigEditMs = System.currentTimeMillis();
        this.clientConfig = AiHuntConfig.fromJson(cfg.toJson());
        if (class_310.method_1551() == null || !ClientPlayNetworking.canSend(AiHuntBridge.PACKET_C2S)) return;
        class_2540 buf = PacketByteBufs.create();
        buf.writeByte(C2S_SET_CONFIG);
        buf.method_10814(this.clientConfig.toJson());
        ClientPlayNetworking.send(AiHuntBridge.PACKET_C2S, buf);
    }

    public void sendSimpleAction(String action) {
        if (class_310.method_1551() == null || !ClientPlayNetworking.canSend(AiHuntBridge.PACKET_C2S)) return;
        class_2540 buf = PacketByteBufs.create();
        buf.writeByte(C2S_SIMPLE_ACTION);
        buf.method_10814(action);
        ClientPlayNetworking.send(AiHuntBridge.PACKET_C2S, buf);
    }

    public void sendUnifiedSkinUpload(byte[] pngBytes, boolean slim) {
        if (class_310.method_1551() == null || !ClientPlayNetworking.canSend(AiHuntBridge.PACKET_C2S)) return;
        class_2540 buf = PacketByteBufs.create();
        buf.writeByte(C2S_UPLOAD_SKIN);
        buf.writeBoolean(slim);
        buf.writeInt(pngBytes.length);
        buf.writeBytes(pngBytes);
        ClientPlayNetworking.send(AiHuntBridge.PACKET_C2S, buf);
    }

    private void broadcastState(MinecraftServer server) {
        if (server == null) return;
        for (class_3222 p : server.method_3760().method_14571()) {
            sendStateToPlayer(p);
        }
    }

    private void sendStateToPlayer(class_3222 player) {
        class_2540 buf = PacketByteBufs.create();
        buf.writeByte(OP_SYNC_STATE);
        buf.method_10814(serverConfig.toJson());
        buf.writeInt(pool.getTotalSpawnedCount());
        buf.writeInt(pool.getRemainingAliveCount());
        buf.writeInt(pool.getActiveEntityCount());
        buf.writeInt(challenge.downedPlayers.size());
        buf.writeInt(challenge.reviveCharges);
        buf.writeInt(challenge.killProgress);
        buf.writeInt(pool.getSpawnPoints().size());
        buf.writeBoolean(challenge.hasAnyTargetablePlayer(AiHuntBridge.SERVER, serverConfig));
        buf.method_10814(challenge.state.name());
        ServerPlayNetworking.send(player, AiHuntBridge.PACKET_S2C, buf);
    }

    private void sendUnifiedSkinToPlayer(class_3222 player, byte[] bytes, boolean slim) {
        if (bytes == null || bytes.length == 0) return;
        class_2540 buf = PacketByteBufs.create();
        buf.writeByte(OP_SYNC_UNIFIED_SKIN);
        buf.writeBoolean(slim);
        buf.writeInt(bytes.length);
        buf.writeBytes(bytes);
        ServerPlayNetworking.send(player, AiHuntBridge.PACKET_S2C, buf);
    }

    public static void sendCompassToPlayer(class_3222 player, boolean active, String dimId, int x, int y, int z) {
        if (player == null) return;
        class_2540 buf = PacketByteBufs.create();
        buf.writeByte(OP_SYNC_COMPASS);
        buf.writeBoolean(active);
        buf.method_10814(dimId != null ? dimId : "minecraft:overworld");
        buf.writeInt(x);
        buf.writeInt(y);
        buf.writeInt(z);
        ServerPlayNetworking.send(player, AiHuntBridge.PACKET_S2C, buf);
    }

    @Override
    public class_4208 getCompassTarget(class_638 world, class_1799 stack, class_1297 entity) {
        return clientCompassActive ? clientCompassPos : null;
    }

    @Override
    public boolean isCompassActive() {
        return clientCompassActive && clientCompassPos != null;
    }

    @Override
    public net.minecraft.class_437 createConfigScreen(net.minecraft.class_437 parent) {
        return new AiHuntMenuScreen(this);
    }

    @Override
    public void forceCleanupOnDisable(MinecraftServer server) {
        if (server != null) {
            cleanupMlgWater(server, true);
            pool.clearAll(server);
            blackboard.clear();
            challenge.restoreDownedPlayers(server);
            challenge.resetMatchState(false, serverConfig.freezeAi);
            broadcastState(server);
        }
    }

    private static final class class_5321Helper {
        static void recordPlayerPortals(class_1937 world, class_3222 player, SwarmBlackboard board, long tick) {
            if (!(world instanceof net.minecraft.class_3218 sw)) return;
            class_2338 portal = DimensionChaser.findNearbyPortal(sw, player.method_24515(), 8);
            if (portal != null) {
                String bid = McItems.blockId(sw.method_8320(portal).method_26204());
                var from = sw.method_27983();
                if (bid.equals("nether_portal")) {
                    var to = from.equals(class_1937.field_25180) ? class_1937.field_25179 : class_1937.field_25180;
                    board.reportPortal(from, portal, to, tick);
                } else if (bid.equals("end_portal")) {
                    var to = from.equals(class_1937.field_25181) ? class_1937.field_25179 : class_1937.field_25181;
                    board.reportPortal(from, portal, to, tick);
                }
            }
        }
    }
}
