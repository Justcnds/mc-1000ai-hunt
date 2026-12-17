package com.aihunt.hot;

import com.aihunt.shell.AiHuntBridge;
import com.aihunt.shell.HunterEntity;
import net.minecraft.class_1297;
import net.minecraft.class_1542;
import net.minecraft.class_1799;
import net.minecraft.class_1937;
import net.minecraft.class_238;
import net.minecraft.class_2561;
import net.minecraft.class_3218;
import net.minecraft.class_3222;
import net.minecraft.class_5321;
import net.minecraft.server.MinecraftServer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

public final class VirtualHunterPool {
    public record SpawnPoint(class_5321<class_1937> dimension, double x, double y, double z) {}

    private final List<SpawnPoint> customSpawnPoints = new ArrayList<>();
    private final List<VirtualHunterRecord> records = new ArrayList<>();
    private final Map<UUID, VirtualHunterRecord> activeByUuid = new HashMap<>();
    private final Map<UUID, Integer> entityEpochMap = new HashMap<>();
    private final Random random = new Random();
    private int matchEpoch = (int) (System.currentTimeMillis() & 0x7FFFFFFF);

    public int getMatchEpoch() {
        return matchEpoch;
    }

    public void setEntityEpoch(UUID uuid, int epoch) {
        entityEpochMap.put(uuid, epoch);
    }

    public int getEntityEpoch(UUID uuid) {
        return entityEpochMap.getOrDefault(uuid, matchEpoch);
    }

    public void addSpawnPoint(class_5321<class_1937> dim, double x, double y, double z) {
        customSpawnPoints.add(new SpawnPoint(dim, x, y, z));
    }

    public boolean removeLastSpawnPoint() {
        if (customSpawnPoints.isEmpty()) return false;
        customSpawnPoints.remove(customSpawnPoints.size() - 1);
        return true;
    }

    public void clearSpawnPoints() {
        customSpawnPoints.clear();
    }

    public List<SpawnPoint> getSpawnPoints() {
        return customSpawnPoints;
    }

    public int getTotalSpawnedCount() {
        return records.size();
    }

    public int getRemainingAliveCount() {
        int c = 0;
        for (VirtualHunterRecord r : records) {
            if (r.alive) c++;
        }
        return c;
    }

    public int getActiveEntityCount() {
        return activeByUuid.size();
    }

    public VirtualHunterRecord getByHunterId(int hid) {
        if (hid >= 1 && hid <= records.size()) {
            return records.get(hid - 1);
        }
        return null;
    }

    public VirtualHunterRecord getByEntity(HunterEntity entity) {
        if (entity == null) return null;
        return activeByUuid.get(entity.method_5667());
    }

    /** Ensures strict 1-to-1 binding: adopts a chunk-reloaded match entity or discards duplicates/stale clones. */
    public VirtualHunterRecord resolveOrDiscardEntity(HunterEntity entity) {
        if (entity == null) return null;
        UUID uuid = entity.method_5667();
        VirtualHunterRecord rec = activeByUuid.get(uuid);
        if (rec != null) {
            return rec;
        }
        if (records.isEmpty()) {
            // Discard orphan/chunk-saved hunters from an earlier cleared match
            int entEpoch = entityEpochMap.getOrDefault(uuid, 0);
            if (entEpoch != 0 && entEpoch != matchEpoch) {
                entity.method_31472();
            }
            return null;
        }
        int entEpoch = entityEpochMap.getOrDefault(uuid, matchEpoch);
        int hid = entity.getHunterId();
        VirtualHunterRecord candidate = getByHunterId(hid);
        if (entEpoch == matchEpoch && candidate != null && candidate.alive && candidate.activeEntityUuid == null) {
            candidate.activeEntityUuid = uuid;
            activeByUuid.put(uuid, candidate);
            return candidate;
        }
        // Duplicate clone or stale entity from an old match / unloaded chunk -> remove cleanly!
        entity.method_31472();
        return null;
    }

    public void clearAll(MinecraftServer server) {
        matchEpoch = (int) ((System.nanoTime() ^ System.currentTimeMillis()) & 0x7FFFFFFF);
        if (matchEpoch == 0) matchEpoch = 1;
        if (server != null) {
            for (class_3218 sw : server.method_3738()) {
                List<HunterEntity> toRemove = new ArrayList<>();
                for (class_1297 e : sw.method_27909()) {
                    if (e instanceof HunterEntity h) toRemove.add(h);
                }
                for (HunterEntity h : toRemove) {
                    h.method_31472();
                }
            }
        }
        records.clear();
        activeByUuid.clear();
        entityEpochMap.clear();
    }

    public int spawnSquad(MinecraftServer server, class_3222 anchorPlayer, AiHuntConfig cfg, int count) {
        clearAll(server);
        if (server == null || count <= 0) return 0;

        class_5321<class_1937> fallbackDim = anchorPlayer != null
                ? anchorPlayer.method_37908().method_27983()
                : class_1937.field_25179;
        double ax = anchorPlayer != null ? anchorPlayer.method_23317() : 0;
        double ay = anchorPlayer != null ? anchorPlayer.method_23318() : 64;
        double az = anchorPlayer != null ? anchorPlayer.method_23321() : 0;

        for (int i = 1; i <= count; i++) {
            class_5321<class_1937> dim;
            double sx, sy, sz;
            if (!customSpawnPoints.isEmpty()) {
                SpawnPoint sp = customSpawnPoints.get((i - 1) % customSpawnPoints.size());
                dim = sp.dimension();
                double angle = ((i - 1) / Math.max(1, customSpawnPoints.size())) * 2.39996;
                double rad = Math.min(8.0, 0.8 + ((i - 1) / Math.max(1, customSpawnPoints.size())) * 0.6);
                sx = sp.x() + Math.cos(angle) * rad;
                sz = sp.z() + Math.sin(angle) * rad;
                sy = sp.y();
            } else {
                dim = fallbackDim;
                double angle = (i * 2.3999632); // Golden angle ring
                double rad = 18.0 + Math.sqrt(i) * 2.4;
                sx = ax + Math.cos(angle) * rad;
                sz = az + Math.sin(angle) * rad;
                sy = ay;
            }
            VirtualHunterRecord rec = new VirtualHunterRecord(i, random.nextInt(100000), dim, sx, sy, sz);
            records.add(rec);
        }

        rebalanceLod(server, cfg, null, 0);
        return records.size();
    }

    public void assignTargetsBalanced(MinecraftServer server, ChallengeManager challenge, AiHuntConfig cfg, long tick) {
        if (challenge == null || server == null) return;
        List<class_3222> targets = challenge.getTargetablePlayers(server, cfg);
        if (targets.isEmpty()) return;
        for (VirtualHunterRecord rec : records) {
            if (!rec.alive) continue;
            class_3222 chosen = targets.get(Math.floorMod(rec.hunterId, targets.size()));
            rec.assignedTargetUuid = chosen.method_5667();
            rec.lastAssignedTick = tick;
        }
    }

    private void maintainTargetDistribution(List<class_3222> targets, long tick, boolean rebalanceSkew) {
        if (targets == null || targets.isEmpty()) return;
        Map<UUID, class_3222> byUuid = new HashMap<>();
        Map<UUID, Integer> counts = new HashMap<>();
        for (class_3222 p : targets) {
            byUuid.put(p.method_5667(), p);
            counts.put(p.method_5667(), 0);
        }

        int aliveCount = 0;
        for (VirtualHunterRecord rec : records) {
            if (!rec.alive) continue;
            aliveCount++;
            if (rec.assignedTargetUuid == null || !byUuid.containsKey(rec.assignedTargetUuid)) {
                class_3222 picked = targets.get(Math.floorMod(rec.hunterId, targets.size()));
                rec.assignedTargetUuid = picked.method_5667();
                rec.lastAssignedTick = tick;
            }
            counts.merge(rec.assignedTargetUuid, 1, Integer::sum);
        }

        if (!rebalanceSkew || targets.size() < 2 || aliveCount < 2) return;
        int maxAllowed = Math.max(1, (aliveCount + targets.size() - 1) / targets.size());
        for (VirtualHunterRecord rec : records) {
            if (!rec.alive || tick < rec.retaliateUntilTick) continue;
            int curCount = counts.getOrDefault(rec.assignedTargetUuid, 0);
            if (curCount <= maxAllowed) continue;

            // Find an under-targeted player
            UUID needyUuid = null;
            int minCount = curCount - 1;
            for (class_3222 p : targets) {
                int c = counts.getOrDefault(p.method_5667(), 0);
                if (c < minCount) {
                    minCount = c;
                    needyUuid = p.method_5667();
                }
            }
            if (needyUuid == null) break;

            // Avoid peeling off a hunter currently fighting right next to its target (<= 36 blocks)
            class_3222 curTarget = byUuid.get(rec.assignedTargetUuid);
            if (curTarget != null && curTarget.method_37908().method_27983().equals(rec.dimension)) {
                double dx = curTarget.method_23317() - rec.x;
                double dz = curTarget.method_23321() - rec.z;
                if (dx * dx + dz * dz <= 36.0 * 36.0) continue;
            }

            counts.put(rec.assignedTargetUuid, curCount - 1);
            rec.assignedTargetUuid = needyUuid;
            rec.lastAssignedTick = tick;
            counts.put(needyUuid, minCount + 1);
        }
    }

    private static class_3222 findPlayerByUuid(List<class_3222> players, UUID uuid) {
        if (uuid == null || players == null) return null;
        for (class_3222 p : players) {
            if (p.method_5667().equals(uuid)) return p;
        }
        return null;
    }

    public void tickPool(MinecraftServer server, SwarmBlackboard board, AiHuntConfig cfg, ChallengeManager challenge, long tick) {
        if (records.isEmpty()) return;

        // Stop virtual marching and new LOD materializations once match has ended (VICTORY or DEFEAT)
        if (challenge.state != ChallengeManager.MatchState.RUNNING
                && challenge.state != ChallengeManager.MatchState.FROZEN) {
            return;
        }

        // Prune dead/unloaded entity links cleanly
        if (tick % 5 == 0) {
            activeByUuid.entrySet().removeIf(entry -> {
                VirtualHunterRecord rec = entry.getValue();
                if (!rec.alive) {
                    if (entry.getKey().equals(rec.activeEntityUuid)) rec.activeEntityUuid = null;
                    return true;
                }
                HunterEntity ent = findEntityByUuid(server, entry.getKey(), rec.dimension);
                if (ent == null || !ent.method_5805()) {
                    if (entry.getKey().equals(rec.activeEntityUuid)) rec.activeEntityUuid = null;
                    return true;
                }
                return false;
            });
        }

        // Virtual progression + balanced target allocation + staggered LOD rebalancing
        if (tick % 10 == 0) {
            List<class_3222> targets = challenge.getTargetablePlayers(server, cfg);
            if (targets.isEmpty()) {
                targets = ChallengeManager.getLivingChallengePlayers(server);
            }
            maintainTargetDistribution(targets, tick, tick % 200 == 0);
            for (VirtualHunterRecord rec : records) {
                if (rec.alive && !rec.isMaterialized()) {
                    rec.tickVirtualProgression(board, cfg, tick);
                    if (cfg.portalChasing && !targets.isEmpty() && !cfg.freezeAi) {
                        class_3222 assignedPlayer = findPlayerByUuid(targets, rec.assignedTargetUuid);
                        if (assignedPlayer != null) {
                            net.minecraft.class_5321<class_1937> pd = assignedPlayer.method_37908().method_27983();
                            if (!pd.equals(rec.dimension) && board.getPortal(rec.dimension, pd) != null) {
                                rec.tryVirtualPortalTransition(board, pd, tick);
                                continue;
                            }
                        }
                        boolean sameDimHasPlayer = false;
                        for (class_3222 p : targets) {
                            if (p.method_37908().method_27983().equals(rec.dimension)) {
                                sameDimHasPlayer = true;
                                break;
                            }
                        }
                        if (!sameDimHasPlayer) {
                            net.minecraft.class_5321<class_1937> targetDim = targets.get(0).method_37908().method_27983();
                            for (class_3222 p : targets) {
                                class_5321<class_1937> pd = p.method_37908().method_27983();
                                if (board.getPortal(rec.dimension, pd) != null) {
                                    targetDim = pd;
                                    break;
                                }
                            }
                            rec.tryVirtualPortalTransition(board, targetDim, tick);
                        }
                    }
                }
            }
        }
        if (tick % 4 == 0) {
            rebalanceLod(server, cfg, challenge, tick);
        }

        // Surplus gear sharing between close active hunters
        if (tick % 40 == 0 && !cfg.freezeAi) {
            performGearSharing(server, cfg);
        }
    }

    private void rebalanceLod(MinecraftServer server, AiHuntConfig cfg, ChallengeManager challenge, long tick) {
        List<class_3222> livingPlayers = challenge != null
                ? challenge.getTargetablePlayers(server, cfg)
                : ChallengeManager.getLivingChallengePlayers(server);
        if (livingPlayers.isEmpty()) {
            livingPlayers = server.method_3760().method_14571();
        }
        if (livingPlayers.isEmpty()) return;
        final List<class_3222> players = livingPlayers;

        double actR = cfg.activationRadius;
        double deactSq = (actR + 24.0) * (actR + 24.0);
        double actSq = actR * actR;

        // 1. Dematerialize distant active hunters cleanly preserving HP & inventory
        for (VirtualHunterRecord rec : records) {
            if (!rec.alive || !rec.isMaterialized()) continue;
            HunterEntity ent = findEntityByUuid(server, rec.activeEntityUuid, rec.dimension);
            if (ent == null) {
                activeByUuid.remove(rec.activeEntityUuid);
                rec.activeEntityUuid = null;
                continue;
            }
            double minSq = minDistSqToPlayers(ent.method_37908().method_27983(), ent.method_23317(), ent.method_23321(), players);
            if (minSq > deactSq) {
                rec.x = ent.method_23317();
                rec.y = ent.method_23318();
                rec.z = ent.method_23321();
                rec.hp = ent.method_6032();
                activeByUuid.remove(rec.activeEntityUuid);
                activeByUuid.remove(ent.method_5667());
                rec.activeEntityUuid = null;
                ent.method_31472();
            }
        }

        // 1.5 If active cap is full and some player has 0 nearby active hunters, free up to 2 distant crowded slots
        if (players.size() >= 2 && activeByUuid.size() >= cfg.maxActiveEntities) {
            Map<UUID, Integer> activeNearPlayer = new HashMap<>();
            Map<UUID, List<VirtualHunterRecord>> ownedRecords = new HashMap<>();
            for (class_3222 p : players) {
                activeNearPlayer.put(p.method_5667(), 0);
                ownedRecords.put(p.method_5667(), new ArrayList<>());
            }
            for (VirtualHunterRecord rec : records) {
                if (!rec.alive || !rec.isMaterialized()) continue;
                class_3222 closestP = null;
                double closestD2 = Double.MAX_VALUE;
                for (class_3222 p : players) {
                    if (!p.method_37908().method_27983().equals(rec.dimension)) continue;
                    double dx = p.method_23317() - rec.x;
                    double dz = p.method_23321() - rec.z;
                    double d2 = dx * dx + dz * dz;
                    if (d2 < closestD2) {
                        closestD2 = d2;
                        closestP = p;
                    }
                }
                if (closestP != null) {
                    activeNearPlayer.merge(closestP.method_5667(), 1, Integer::sum);
                    ownedRecords.get(closestP.method_5667()).add(rec);
                }
            }
            boolean anyUntouchedPlayerNeedsMaterialize = false;
            for (class_3222 p : players) {
                if (activeNearPlayer.getOrDefault(p.method_5667(), 0) == 0) {
                    for (VirtualHunterRecord v : records) {
                        if (v.alive && !v.isMaterialized() && v.dimension.equals(p.method_37908().method_27983())) {
                            double dx = p.method_23317() - v.x;
                            double dz = p.method_23321() - v.z;
                            if (dx * dx + dz * dz <= actSq) {
                                anyUntouchedPlayerNeedsMaterialize = true;
                                break;
                            }
                        }
                    }
                }
                if (anyUntouchedPlayerNeedsMaterialize) break;
            }
            if (anyUntouchedPlayerNeedsMaterialize) {
                int fairShare = Math.max(2, cfg.maxActiveEntities / players.size());
                int freed = 0;
                for (Map.Entry<UUID, List<VirtualHunterRecord>> e : ownedRecords.entrySet()) {
                    if (freed >= 2) break;
                    if (e.getValue().size() <= fairShare) continue;
                    class_3222 owner = findPlayerByUuid(players, e.getKey());
                    if (owner == null) continue;
                    for (VirtualHunterRecord rec : e.getValue()) {
                        if (freed >= 2) break;
                        double dx = owner.method_23317() - rec.x;
                        double dz = owner.method_23321() - rec.z;
                        if (dx * dx + dz * dz <= 28.0 * 28.0) continue;
                        HunterEntity ent = findEntityByUuid(server, rec.activeEntityUuid, rec.dimension);
                        if (ent != null) {
                            rec.x = ent.method_23317();
                            rec.y = ent.method_23318();
                            rec.z = ent.method_23321();
                            rec.hp = ent.method_6032();
                            activeByUuid.remove(rec.activeEntityUuid);
                            activeByUuid.remove(ent.method_5667());
                            rec.activeEntityUuid = null;
                            ent.method_31472();
                            freed++;
                        }
                    }
                }
            }
        }

        // 2. Materialize closest virtual hunters up to maxActiveEntities (max 16 per tick to avoid spawn lag spike)
        int budget = Math.min(cfg.maxActiveEntities - activeByUuid.size(), tick == 0 ? 25 : 16);
        if (budget <= 0) return;

        // Prefer virtual hunters within activationRadius, or pull virtual hunters into perimeter if none within radius and active < maxActiveEntities
        List<VirtualHunterRecord> candidates = new ArrayList<>();
        for (VirtualHunterRecord rec : records) {
            if (rec.alive && !rec.isMaterialized()) {
                candidates.add(rec);
            }
        }
        candidates.sort((a, b) -> Double.compare(
                minDistSqToPlayers(a.dimension, a.x, a.z, players),
                minDistSqToPlayers(b.dimension, b.x, b.z, players)
        ));

        for (VirtualHunterRecord rec : candidates) {
            if (budget <= 0) break;
            double minSq = minDistSqToPlayers(rec.dimension, rec.x, rec.z, players);
            // Pure real-distance materialization: only spawn when the hunter actually walked inside activationRadius!
            if (minSq <= actSq) {
                class_3218 world = server.method_3847(rec.dimension);
                if (world == null) continue;
                double spawnY = DimensionChaser.findSafeStandY(world, (int) Math.floor(rec.x), (int) Math.floor(rec.z), (int) Math.round(rec.y));
                if (materializeRecord(world, rec, rec.x, spawnY, rec.z)) {
                    budget--;
                }
            } else {
                // Sorted ascending by distance; remaining candidates are even further away
                break;
            }
        }
    }

    private boolean materializeRecord(class_3218 world, VirtualHunterRecord rec, double x, double y, double z) {
        if (rec.activeEntityUuid != null || !rec.alive) return false;
        // Check if an existing entity for this hunterId is already loaded in nearby chunks (avoid clone duplication!)
        class_238 nearby = new class_238(x - 16, y - 32, z - 16, x + 16, y + 32, z + 16);
        for (HunterEntity existing : world.method_18023(AiHuntBridge.HUNTER_TYPE, nearby,
                h -> h.method_5805() && h.getHunterId() == rec.hunterId
                        && entityEpochMap.getOrDefault(h.method_5667(), matchEpoch) == matchEpoch)) {
            rec.activeEntityUuid = existing.method_5667();
            activeByUuid.put(existing.method_5667(), rec);
            return false;
        }

        HunterEntity entity = AiHuntBridge.HUNTER_TYPE.method_5883(world);
        if (entity == null) return false;
        entityEpochMap.put(entity.method_5667(), matchEpoch);
        entity.method_5808(x, y, z, random.nextFloat() * 360f, 0f);
        entity.setHunterId(rec.hunterId);
        entity.setSkinSeed(rec.skinSeed);
        entity.setHunterLabel(rec.displayName);
        entity.method_5665(class_2561.method_43470(rec.displayName));
        entity.method_5880(true);
        entity.method_6033(Math.max(1.0f, Math.min(rec.hp, entity.method_6063())));
        entity.method_5942().method_6354(true);
        var speedAttr = entity.method_5996(net.minecraft.class_5134.field_23719);
        if (speedAttr != null) speedAttr.method_6192(0.34);
        rec.inventory.forceResyncEquipment();
        rec.inventory.syncEquipmentToEntity(entity, null);

        if (world.method_8649(entity)) {
            rec.activeEntityUuid = entity.method_5667();
            rec.x = x;
            rec.y = y;
            rec.z = z;
            activeByUuid.put(entity.method_5667(), rec);
            return true;
        }
        return false;
    }

    private void performGearSharing(MinecraftServer server, AiHuntConfig cfg) {
        List<VirtualHunterRecord> activeList = new ArrayList<>(activeByUuid.values());
        for (int i = 0; i < activeList.size(); i++) {
            VirtualHunterRecord a = activeList.get(i);
            class_1799 spare = a.inventory.takeShareableSpare();
            if (spare.method_7960()) continue;
            boolean given = false;
            for (int j = 0; j < activeList.size(); j++) {
                if (i == j) continue;
                VirtualHunterRecord b = activeList.get(j);
                if (!a.dimension.equals(b.dimension)) continue;
                double d2 = (a.x - b.x) * (a.x - b.x) + (a.z - b.z) * (a.z - b.z);
                if (d2 <= 36.0 && b.inventory.getBestPickaxeTier() == 0) {
                    if (b.inventory.addItem(spare)) {
                        given = true;
                        break;
                    }
                }
            }
            if (!given) {
                a.inventory.addItem(spare);
            }
        }
    }

    public void onEntityChangedDimension(UUID oldUuid, HunterEntity newEnt, VirtualHunterRecord rec) {
        if (newEnt == null || rec == null) return;
        UUID newUuid = newEnt.method_5667();
        if (oldUuid != null && !oldUuid.equals(newUuid)) {
            activeByUuid.remove(oldUuid);
        }
        rec.activeEntityUuid = newUuid;
        activeByUuid.put(newUuid, rec);
        entityEpochMap.put(newUuid, matchEpoch);
        newEnt.setHunterId(rec.hunterId);
        newEnt.setSkinSeed(rec.skinSeed);
        newEnt.setHunterLabel(rec.displayName);
        newEnt.method_5665(class_2561.method_43470(rec.displayName));
        newEnt.method_5880(true);
        rec.inventory.forceResyncEquipment();
        rec.inventory.syncEquipmentToEntity(newEnt, null);
    }

    public void onHunterKilled(HunterEntity entity) {
        VirtualHunterRecord rec = getByEntity(entity);
        if (rec != null) {
            rec.alive = false;
            rec.activeEntityUuid = null;
            activeByUuid.remove(entity.method_5667());
            // Drop real inventory items on world floor on death!
            if (entity.method_37908() instanceof class_3218 sw) {
                for (class_1799 drop : rec.inventory.dropAllItems()) {
                    if (!drop.method_7960()) {
                        class_1542 itemEnt = new class_1542(sw, entity.method_23317(), entity.method_23318() + 0.5, entity.method_23321(), drop);
                        sw.method_8649(itemEnt);
                    }
                }
            }
        }
    }

    private static double minDistSqToPlayers(class_5321<class_1937> dim, double x, double z, List<class_3222> players) {
        double best = Double.MAX_VALUE;
        for (class_3222 p : players) {
            if (!p.method_37908().method_27983().equals(dim)) continue;
            double dx = p.method_23317() - x;
            double dz = p.method_23321() - z;
            double d2 = dx * dx + dz * dz;
            if (d2 < best) best = d2;
        }
        return best;
    }

    private static HunterEntity findEntityByUuid(MinecraftServer server, UUID uuid, class_5321<class_1937> dim) {
        if (uuid == null || server == null) return null;
        class_3218 sw = server.method_3847(dim);
        if (sw != null) {
            class_1297 e = sw.method_14190(uuid);
            if (e instanceof HunterEntity h) return h;
        }
        for (class_3218 any : server.method_3738()) {
            class_1297 e = any.method_14190(uuid);
            if (e instanceof HunterEntity h) return h;
        }
        return null;
    }
}
