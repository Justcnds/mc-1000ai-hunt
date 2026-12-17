package com.aihunt.hot;

import net.minecraft.class_1937;
import net.minecraft.class_2338;
import net.minecraft.class_5321;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class SwarmBlackboard {
    public record Sighting(class_5321<class_1937> dimension, double x, double y, double z, long tick) {}
    public record PortalLink(class_5321<class_1937> fromDim, class_2338 pos, class_5321<class_1937> toDim, class_2338 exitPos, long tick) {}

    private static final class Reservation {
        final Set<Integer> hunterIds = new HashSet<>();
        long lastTick;
    }

    private final Map<class_5321<class_1937>, Map<UUID, Sighting>> playerSightings = new ConcurrentHashMap<>();
    private final Map<String, PortalLink> portals = new ConcurrentHashMap<>();
    private final Map<Long, Reservation> reservations = new HashMap<>();
    private final Map<Long, Long> protectedScaffolds = new HashMap<>();
    private final Map<Long, MlgWaterEntry> activeMlgWater = new HashMap<>();
    private final Set<Long> emptiedChests = new HashSet<>();

    public record MlgWaterEntry(net.minecraft.class_5321<class_1937> dimension, class_2338 pos, int hunterId, long pickupTick) {}

    public void clear() {
        playerSightings.clear();
        portals.clear();
        reservations.clear();
        protectedScaffolds.clear();
        activeMlgWater.clear();
        emptiedChests.clear();
    }

    public void reportPlayerSighting(class_5321<class_1937> dim, UUID playerUuid, double x, double y, double z, long tick) {
        if (dim == null || playerUuid == null) return;
        playerSightings.computeIfAbsent(dim, k -> new ConcurrentHashMap<>())
                .put(playerUuid, new Sighting(dim, x, y, z, tick));
    }

    public void removePlayerSighting(UUID playerUuid) {
        if (playerUuid == null) return;
        for (Map<UUID, Sighting> map : playerSightings.values()) {
            map.remove(playerUuid);
        }
    }

    public Sighting getSighting(class_5321<class_1937> dim) {
        return getSighting(dim, null, 0.0, 0.0);
    }

    public Sighting getSighting(class_5321<class_1937> dim, UUID preferredPlayerUuid, double fromX, double fromZ) {
        Map<UUID, Sighting> map = playerSightings.get(dim);
        if (map == null || map.isEmpty()) return null;
        if (preferredPlayerUuid != null) {
            Sighting direct = map.get(preferredPlayerUuid);
            if (direct != null) return direct;
        }
        Sighting best = null;
        double bestDistSq = Double.MAX_VALUE;
        for (Sighting s : map.values()) {
            double dx = s.x() - fromX;
            double dz = s.z() - fromZ;
            double d2 = dx * dx + dz * dz;
            if (d2 < bestDistSq) {
                bestDistSq = d2;
                best = s;
            }
        }
        return best;
    }

    public void reportPortal(class_5321<class_1937> fromDim, class_2338 pos, class_5321<class_1937> toDim, long tick) {
        if (fromDim.equals(toDim)) return;
        String key = fromDim.method_29177() + "->" + toDim.method_29177();
        PortalLink existing = portals.get(key);
        if (existing != null && existing.exitPos() != null && existing.pos().method_10262(pos) >= 256.0 && tick - existing.tick() < 600) {
            return;
        }
        class_2338 preservedExit = (existing != null && existing.pos().method_10262(pos) < 256.0) ? existing.exitPos() : null;
        portals.put(key, new PortalLink(fromDim, pos.method_10062(), toDim, preservedExit, tick));
    }

    public void reportPortalTransition(class_5321<class_1937> fromDim, class_2338 entryPos,
                                       class_5321<class_1937> toDim, class_2338 exitPos, long tick) {
        if (fromDim.equals(toDim)) return;
        String key = fromDim.method_29177() + "->" + toDim.method_29177();
        class_2338 frozenEntry = entryPos.method_10062();
        class_2338 frozenExit = exitPos != null ? exitPos.method_10062() : null;
        portals.put(key, new PortalLink(fromDim, frozenEntry, toDim, frozenExit, tick));
    }

    public PortalLink getPortal(class_5321<class_1937> fromDim, class_5321<class_1937> toDim) {
        return portals.get(fromDim.method_29177() + "->" + toDim.method_29177());
    }

    public static long treeClusterKey(class_2338 pos) {
        long cx = (pos.method_10263() >> 2) & 0xFFFFFFFFL;
        long cz = (pos.method_10260() >> 2) & 0xFFFFFFFFL;
        return (cx | (cz << 32)) ^ 0x55AA55AA55AA55AAL;
    }

    public synchronized boolean canReserve(long blockPosLong, int hunterId, long tick, int maxConcurrent) {
        Reservation res = reservations.get(blockPosLong);
        if (res == null || tick - res.lastTick > 100) return true;
        if (res.hunterIds.contains(hunterId)) return true;
        return res.hunterIds.size() < maxConcurrent;
    }

    public synchronized boolean tryReserve(long blockPosLong, int hunterId, long tick, int maxConcurrent) {
        Reservation res = reservations.computeIfAbsent(blockPosLong, k -> new Reservation());
        if (tick - res.lastTick > 100) {
            res.hunterIds.clear();
        }
        if (res.hunterIds.contains(hunterId)) {
            res.lastTick = tick;
            return true;
        }
        if (res.hunterIds.size() >= maxConcurrent) {
            return false;
        }
        res.hunterIds.add(hunterId);
        res.lastTick = tick;
        return true;
    }

    public synchronized void releaseReservation(long blockPosLong, int hunterId) {
        Reservation res = reservations.get(blockPosLong);
        if (res != null) {
            res.hunterIds.remove(hunterId);
            if (res.hunterIds.isEmpty()) reservations.remove(blockPosLong);
        }
    }

    public synchronized void markProtectedScaffold(long blockPosLong, long tick) {
        protectedScaffolds.put(blockPosLong, tick);
    }

    public synchronized boolean isProtectedScaffold(long blockPosLong, long tick) {
        Long t = protectedScaffolds.get(blockPosLong);
        if (t == null) return false;
        if (tick - t > 400) {
            protectedScaffolds.remove(blockPosLong);
            return false;
        }
        return true;
    }

    public synchronized void pruneReservations(long tick) {
        if (tick % 40 != 0) return;
        Iterator<Map.Entry<Long, Reservation>> it = reservations.entrySet().iterator();
        while (it.hasNext()) {
            if (tick - it.next().getValue().lastTick > 120) {
                it.remove();
            }
        }
        if (tick % 200 == 0) {
            protectedScaffolds.entrySet().removeIf(e -> tick - e.getValue() > 400);
        }
    }

    public synchronized void registerMlgWater(net.minecraft.class_5321<class_1937> dim, class_2338 pos, int hunterId, long pickupTick) {
        activeMlgWater.put(pos.method_10063(), new MlgWaterEntry(dim, pos.method_10062(), hunterId, pickupTick));
    }

    public synchronized java.util.List<MlgWaterEntry> popExpiredMlgWater(long tick) {
        if (activeMlgWater.isEmpty()) return java.util.Collections.emptyList();
        java.util.List<MlgWaterEntry> due = new java.util.ArrayList<>();
        Iterator<Map.Entry<Long, MlgWaterEntry>> it = activeMlgWater.entrySet().iterator();
        while (it.hasNext()) {
            MlgWaterEntry e = it.next().getValue();
            if (tick >= e.pickupTick()) {
                due.add(e);
                it.remove();
            }
        }
        return due;
    }

    public synchronized java.util.List<MlgWaterEntry> popAllMlgWater() {
        java.util.List<MlgWaterEntry> all = new java.util.ArrayList<>(activeMlgWater.values());
        activeMlgWater.clear();
        return all;
    }

    public synchronized void markChestEmptied(long blockPosLong) {
        emptiedChests.add(blockPosLong);
    }

    public synchronized boolean isChestEmptied(long blockPosLong) {
        return emptiedChests.contains(blockPosLong);
    }
}
