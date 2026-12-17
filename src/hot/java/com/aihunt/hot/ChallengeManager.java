package com.aihunt.hot;

import com.aihunt.shell.HunterEntity;
import net.minecraft.class_1282;
import net.minecraft.class_1293;
import net.minecraft.class_1309;
import net.minecraft.class_1510;
import net.minecraft.class_1934;
import net.minecraft.class_238;
import net.minecraft.class_2561;
import net.minecraft.class_2960;
import net.minecraft.class_3218;
import net.minecraft.class_3222;
import net.minecraft.class_7923;
import net.minecraft.server.MinecraftServer;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public final class ChallengeManager {
    public enum MatchState {
        IDLE,
        FROZEN,
        RUNNING,
        VICTORY_DRAGON,
        VICTORY_ELIMINATED,
        DEFEAT
    }

    public MatchState state = MatchState.IDLE;
    public final Set<UUID> downedPlayers = new HashSet<>();
    public int reviveCharges = 0;
    public int killProgress = 0;
    public int survivalTicksProgress = 0;
    public int totalKills = 0;
    public long matchElapsedTicks = 0;

    public void restoreDownedPlayers(MinecraftServer server) {
        if (server == null) {
            downedPlayers.clear();
            return;
        }
        for (UUID u : new ArrayList<>(downedPlayers)) {
            class_3222 p = server.method_3760().method_14602(u);
            if (p != null) {
                p.method_7336(class_1934.field_9215); // SURVIVAL
            }
        }
        downedPlayers.clear();
    }

    public void resetMatchState(boolean hasSpawnedHunters, boolean frozen) {
        downedPlayers.clear();
        reviveCharges = 0;
        killProgress = 0;
        survivalTicksProgress = 0;
        totalKills = 0;
        matchElapsedTicks = 0;
        if (!hasSpawnedHunters) {
            state = MatchState.IDLE;
        } else {
            state = frozen ? MatchState.FROZEN : MatchState.RUNNING;
        }
    }

    public static List<class_3222> getLivingChallengePlayers(MinecraftServer server) {
        List<class_3222> out = new ArrayList<>();
        if (server == null) return out;
        for (class_3222 p : server.method_3760().method_14571()) {
            if (!p.method_7325() && p.method_5805()) {
                out.add(p);
            }
        }
        return out;
    }

    public List<class_3222> getTargetablePlayers(MinecraftServer server, AiHuntConfig cfg) {
        List<class_3222> out = new ArrayList<>();
        if (server == null || server.method_3760() == null) return out;
        for (class_3222 p : server.method_3760().method_14571()) {
            if (!p.method_7325() && (cfg.targetCreativePlayers || !p.method_7337())
                    && p.method_5805() && !downedPlayers.contains(p.method_5667())) {
                out.add(p);
            }
        }
        out.sort((a, b) -> a.method_5667().compareTo(b.method_5667()));
        return out;
    }

    public class_3222 selectHunterTarget(MinecraftServer server, HunterEntity hunter, VirtualHunterRecord rec,
                                           AiHuntConfig cfg, long tick) {
        if (server == null) return null;

        // 1. Highest priority: retaliate against recent attacker
        if (rec != null && tick < rec.retaliateUntilTick && rec.retaliateTargetUuid != null) {
            class_3222 attacker = server.method_3760().method_14602(rec.retaliateTargetUuid);
            if (isPlayerTargetable(attacker, cfg)
                    && attacker.method_37908().method_27983().equals(hunter.method_37908().method_27983())) {
                return attacker;
            }
        }

        List<class_3222> candidates = getTargetablePlayers(server, cfg);
        if (candidates.isEmpty()) return null;

        // 2. Close-range opportunism: engage any targetable player within 20 blocks in same dimension
        class_3222 closestNearby = null;
        double closestNearbySq = 400.0; // 20.0^2
        for (class_3222 p : candidates) {
            if (p.method_37908() == hunter.method_37908()) {
                double d2 = hunter.method_5858(p);
                if (d2 <= closestNearbySq) {
                    closestNearbySq = d2;
                    closestNearby = p;
                }
            }
        }
        if (closestNearby != null) {
            return closestNearby;
        }

        // 3. Squad-distributed assigned target so hunters do not all dogpile one runner
        if (rec != null && rec.assignedTargetUuid != null) {
            for (class_3222 p : candidates) {
                if (p.method_5667().equals(rec.assignedTargetUuid)) {
                    if (p.method_37908() == hunter.method_37908() || cfg.portalChasing) {
                        return p;
                    }
                    break;
                }
            }
        }

        // 4. Fallback: balanced assignment or nearest in same dimension
        if (rec != null) {
            class_3222 picked = candidates.get(Math.floorMod(rec.hunterId, candidates.size()));
            rec.assignedTargetUuid = picked.method_5667();
            rec.lastAssignedTick = tick;
            return picked;
        }
        return findNearestLivingPlayer(server, hunter, cfg);
    }

    private boolean isPlayerTargetable(class_3222 p, AiHuntConfig cfg) {
        return p != null && !p.method_7325()
                && (cfg.targetCreativePlayers || !p.method_7337())
                && p.method_5805()
                && !downedPlayers.contains(p.method_5667());
    }

    public class_3222 findNearestLivingPlayer(MinecraftServer server, HunterEntity hunter, AiHuntConfig cfg) {
        if (server == null) return null;
        class_3222 bestSameDim = null;
        double bestDistSq = Double.MAX_VALUE;
        class_3222 bestAnyDim = null;

        for (class_3222 p : server.method_3760().method_14571()) {
            if (p.method_7325() || (!cfg.targetCreativePlayers && p.method_7337())
                    || !p.method_5805() || downedPlayers.contains(p.method_5667())) {
                continue;
            }
            if (p.method_37908() == hunter.method_37908()) {
                double d2 = hunter.method_5858(p);
                if (d2 < bestDistSq) {
                    bestDistSq = d2;
                    bestSameDim = p;
                }
            } else if (bestAnyDim == null) {
                bestAnyDim = p;
            }
        }
        return bestSameDim != null ? bestSameDim : bestAnyDim;
    }

    public boolean hasAnyTargetablePlayer(MinecraftServer server, AiHuntConfig cfg) {
        if (server == null) return false;
        for (class_3222 p : server.method_3760().method_14571()) {
            if (!p.method_7325() && (cfg.targetCreativePlayers || !p.method_7337())
                    && p.method_5805() && !downedPlayers.contains(p.method_5667())) {
                return true;
            }
        }
        return false;
    }

    public void tickChallenge(MinecraftServer server, VirtualHunterPool pool, AiHuntConfig cfg) {
        if (server == null) return;
        if (pool.getTotalSpawnedCount() > 0 && (state == MatchState.IDLE || state == MatchState.FROZEN || state == MatchState.RUNNING)) {
            if (cfg.freezeAi && state == MatchState.RUNNING) {
                state = MatchState.FROZEN;
            } else if (!cfg.freezeAi && state == MatchState.FROZEN) {
                state = MatchState.RUNNING;
            }
        }

        if (state != MatchState.RUNNING) return;
        matchElapsedTicks++;

        // Win check: all AIs eliminated
        if (pool.getTotalSpawnedCount() > 0 && pool.getRemainingAliveCount() <= 0) {
            triggerVictory(server, MatchState.VICTORY_ELIMINATED, "§a§l[胜利!] §e全部 " + pool.getTotalSpawnedCount() + " 名 AI 猎手已被击杀！");
            return;
        }

        // Accumulate survival time revive charges when any teammate is downed
        if (!downedPlayers.isEmpty()) {
            survivalTicksProgress++;
            if (survivalTicksProgress >= cfg.reviveTimeRequiredSec * 20) {
                survivalTicksProgress = 0;
                reviveCharges++;
                broadcast(server, "§b[复活充能] §f存活时长已达标，获得 1 次复活充能！(当前: §e" + reviveCharges + "§f，按 §a[F7]§f 复活队友)");
            }
        }

        // Clean stale downed UUIDs if disconnected
        downedPlayers.removeIf(uuid -> server.method_3760().method_14602(uuid) == null);
    }

    public boolean handleLivingAllowDeath(MinecraftServer server, class_1309 entity, class_1282 source, AiHuntConfig cfg) {
        if (!(entity instanceof class_3222 victim) || state != MatchState.RUNNING) {
            return true;
        }
        List<class_3222> allPlayers = server.method_3760().method_14571();
        List<class_3222> otherLiving = new ArrayList<>();
        for (class_3222 p : allPlayers) {
            if (!p.method_5667().equals(victim.method_5667())
                    && !p.method_7325()
                    && !downedPlayers.contains(p.method_5667())
                    && p.method_5805()) {
                otherLiving.add(p);
            }
        }

        if (otherLiving.isEmpty()) {
            // Last living player died -> DEFEAT
            downedPlayers.add(victim.method_5667());
            state = MatchState.DEFEAT;
            broadcast(server, "§c§l[挑战失败] §f全部玩家已阵亡！存活时间: §e" + (matchElapsedTicks / 20) + " 秒，击杀 AI: §e" + totalKills);
            return true;
        }

        // Multiplayer: cancel death, enter Spectator downed mode beside living teammate!
        class_3222 anchor = otherLiving.get(0);
        victim.method_6033(victim.method_6063());
        victim.method_7336(class_1934.field_9219); // SPECTATOR
        victim.method_14251((class_3218) anchor.method_37908(),
                anchor.method_23317(), anchor.method_23318() + 1.5, anchor.method_23321(),
                anchor.method_36454(), anchor.method_36455());
        downedPlayers.add(victim.method_5667());

        broadcast(server, "§e[队友倒地] §b" + victim.method_5477().getString()
                + " §f已进入观战待救！击杀 §c" + cfg.reviveKillsRequired + " §f名 AI 或存活 §c"
                + cfg.reviveTimeRequiredSec + "§f 秒可按 §a[F7]§f 在身边复活队友！");
        return false;
    }

    public void handleAfterDeath(MinecraftServer server, class_1309 entity, AiHuntConfig cfg) {
        if (entity instanceof class_1510 && state == MatchState.RUNNING) {
            triggerVictory(server, MatchState.VICTORY_DRAGON, "§a§l[胜利!] §d末影龙已被击杀！玩家成功顶住 AI 大军通关！");
        } else if (entity instanceof HunterEntity) {
            totalKills++;
            if (state == MatchState.RUNNING && !downedPlayers.isEmpty()) {
                killProgress++;
                if (killProgress >= cfg.reviveKillsRequired) {
                    killProgress = 0;
                    reviveCharges++;
                    broadcast(server, "§b[复活充能] §f击杀充能完成！获得 1 次复活充能 (当前: §e" + reviveCharges + "§f，按 §a[F7]§f 复活队友)");
                }
            }
        }
    }

    public boolean tryReviveTeammate(MinecraftServer server, class_3222 reviver) {
        if (server == null || reviver == null) return false;
        if (reviver.method_7325() || downedPlayers.contains(reviver.method_5667())) {
            reviver.method_7353(class_2561.method_43470("§c只有存活队友才能执行复活！"), false);
            return false;
        }
        if (downedPlayers.isEmpty()) {
            reviver.method_7353(class_2561.method_43470("§7当前没有倒地待复活的队友。"), false);
            return false;
        }
        if (reviveCharges <= 0) {
            reviver.method_7353(class_2561.method_43470("§c复活充能不足！继续击杀 AI 或坚持存活以获取充能。"), false);
            return false;
        }

        UUID targetUuid = downedPlayers.iterator().next();
        class_3222 downed = server.method_3760().method_14602(targetUuid);
        downedPlayers.remove(targetUuid);
        if (downed == null) return false;

        reviveCharges--;
        downed.method_7336(class_1934.field_9215); // SURVIVAL
        downed.method_6033(downed.method_6063());
        downed.method_14251((class_3218) reviver.method_37908(),
                reviver.method_23317() + 0.5, reviver.method_23318(), reviver.method_23321() + 0.5,
                reviver.method_36454(), reviver.method_36455());

        // Grant 5 seconds of Resistance III + Regeneration II to prevent instant spawn-camp death
        var resistance = class_7923.field_41174.method_10223(new class_2960("minecraft", "resistance"));
        var regen = class_7923.field_41174.method_10223(new class_2960("minecraft", "regeneration"));
        if (resistance != null) downed.method_6092(new class_1293(resistance, 100, 2));
        if (regen != null) downed.method_6092(new class_1293(regen, 100, 1));

        broadcast(server, "§a[队友复活!] §b" + reviver.method_5477().getString()
                + " §f在身边复活了 §e" + downed.method_5477().getString() + "§f！(剩余充能: " + reviveCharges + ")");
        return true;
    }

    private void triggerVictory(MinecraftServer server, MatchState winState, String message) {
        state = winState;
        // Restore any downed spectators cleanly on victory
        for (UUID u : new ArrayList<>(downedPlayers)) {
            class_3222 p = server.method_3760().method_14602(u);
            if (p != null) p.method_7336(class_1934.field_9215);
        }
        downedPlayers.clear();
        broadcast(server, message);
    }

    public static void broadcast(MinecraftServer server, String msg) {
        if (server == null) return;
        class_2561 txt = class_2561.method_43470(msg);
        for (class_3222 p : server.method_3760().method_14571()) {
            p.method_7353(txt, false);
        }
    }
}
