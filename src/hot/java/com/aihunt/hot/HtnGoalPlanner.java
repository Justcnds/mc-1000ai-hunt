package com.aihunt.hot;

import com.aihunt.shell.HunterEntity;
import net.minecraft.class_1263;
import net.minecraft.class_1799;
import net.minecraft.class_2248;
import net.minecraft.class_2338;
import net.minecraft.class_2586;
import net.minecraft.class_2680;
import net.minecraft.class_2818;
import net.minecraft.class_3218;

import java.util.Map;

public final class HtnGoalPlanner {
    public enum GoalType {
        HUNT_PLAYER,
        LOOT_CHEST,
        MINE_IRON,
        GATHER_WOOD,
        MINE_STONE,
        PLACE_CRAFTING_TABLE,
        CHASE_PORTAL
    }

    private static long budgetTick = -1;
    private static int scansThisTick = 0;

    private static boolean tryConsumeScanBudget(long tick) {
        if (budgetTick != tick) {
            budgetTick = tick;
            scansThisTick = 0;
        }
        if (scansThisTick >= 4) return false;
        scansThisTick++;
        return true;
    }

    public static GoalType chooseGoal(HunterEntity entity, VirtualHunterRecord rec, SwarmBlackboard board,
                                      AiHuntConfig cfg, double distToTarget, boolean pathBlocked, boolean targetInOtherDim, long tick) {
        if (targetInOtherDim && cfg.portalChasing) {
            rec.cachedGoal = GoalType.CHASE_PORTAL;
            return GoalType.CHASE_PORTAL;
        }
        // Temporarily switch developing/gathering AIs into combat immediately when attacked or approached
        if (!targetInOtherDim && (tick < rec.retaliateUntilTick || distToTarget <= 12.0)) {
            if (rec.currentTaskPos != null) {
                board.releaseReservation(rec.currentTaskPos.method_10063(), rec.hunterId);
                board.releaseReservation(SwarmBlackboard.treeClusterKey(rec.currentTaskPos), rec.hunterId);
                rec.currentTaskPos = null;
                rec.breakTicks = 0;
                entity.method_5942().method_6340();
            }
            rec.cachedGoal = GoalType.HUNT_PLAYER;
            return GoalType.HUNT_PLAYER;
        }
        if (rec.currentTaskPos != null) {
            return rec.cachedGoal;
        }
        if ((tick + rec.hunterId) % 10 != 0) {
            return rec.cachedGoal;
        }

        HunterInventory inv = rec.inventory;
        tryCraftProgressions(entity, rec, tick);

        if ((tick + rec.hunterId) % 30 == 0 && findNearestLootableChest(entity, board, 14) != null) {
            rec.cachedGoal = GoalType.LOOT_CHEST;
            return GoalType.LOOT_CHEST;
        }

        boolean isVanguardRusher = (rec.hunterId % 5) < 2;
        boolean needsPickaxe = inv.getBestPickaxeTier() == 0;
        boolean needsStoneUpgrade = inv.getBestPickaxeTier() == 1 && cfg.aiSkillLevel >= 2;
        boolean needsBlocks = inv.countBuildingBlocks() < 6;

        if (!isVanguardRusher && rec.noResourceCooldown == 0 && (needsPickaxe || needsStoneUpgrade || needsBlocks) && distToTarget > 12.0) {
            if (inv.countLogs() == 0 && inv.countPlanks() < 4 && inv.getBestPickaxeTier() == 0) {
                rec.cachedGoal = GoalType.GATHER_WOOD;
                return GoalType.GATHER_WOOD;
            }
            if (inv.count("crafting_table") > 0 && !hasPlacedCraftingTableNearby(entity, rec, tick, 8)) {
                rec.cachedGoal = GoalType.PLACE_CRAFTING_TABLE;
                return GoalType.PLACE_CRAFTING_TABLE;
            }
            if (needsStoneUpgrade || needsBlocks) {
                rec.cachedGoal = GoalType.MINE_STONE;
                return GoalType.MINE_STONE;
            }
        }

        if (rec.noResourceCooldown == 0 && cfg.aiSkillLevel >= 3 && inv.getBestPickaxeTier() >= 2 && distToTarget > 16.0
                && inv.count("iron_ingot") + inv.count("raw_iron") < 8
                && findNearestOreBlock(entity, board, 8, tick) != null) {
            rec.cachedGoal = GoalType.MINE_IRON;
            return GoalType.MINE_IRON;
        }

        if (rec.noResourceCooldown == 0 && pathBlocked && inv.getBestPickaxeTier() == 0 && inv.countLogs() == 0 && inv.countPlanks() < 4) {
            rec.cachedGoal = GoalType.GATHER_WOOD;
            return GoalType.GATHER_WOOD;
        }

        rec.cachedGoal = GoalType.HUNT_PLAYER;
        return GoalType.HUNT_PLAYER;
    }

    public static void tryCraftProgressions(HunterEntity entity, VirtualHunterRecord rec, long tick) {
        HunterInventory inv = rec.inventory;

        if (inv.countPlanks() < 6 && inv.consume(McItems::isLogItem, 1)) {
            inv.addItem(McItems.stack("oak_planks", 4));
        }
        if (inv.count("stick") < 4 && inv.countPlanks() >= 2 && inv.consume(McItems::isPlankItem, 2)) {
            inv.addItem(McItems.stack("stick", 4));
        }
        if (inv.getBestPickaxeTier() < 3 && inv.count("crafting_table") == 0
                && inv.countPlanks() >= 4
                && !hasPlacedCraftingTableNearby(entity, rec, tick, 10)
                && inv.consume(McItems::isPlankItem, 4)) {
            inv.addItem(McItems.stack("crafting_table", 1));
        }

        boolean nearTable = entity == null || hasPlacedCraftingTableNearby(entity, rec, tick, 6);
        if (nearTable) {
            craftWoodenTier(inv);
            craftStoneTier(inv);
            craftIronTier(inv);
        }
    }

    public static void craftWoodenTier(HunterInventory inv) {
        if (inv.countLogs() > 0 && inv.countPlanks() < 6 && inv.consume(McItems::isLogItem, 1)) {
            inv.addItem(McItems.stack("oak_planks", 4));
        }
        if (inv.count("stick") < 4 && inv.countPlanks() >= 2 && inv.consume(McItems::isPlankItem, 2)) {
            inv.addItem(McItems.stack("stick", 4));
        }
        if (inv.getBestPickaxeTier() < 1 && inv.countPlanks() >= 3 && inv.count("stick") >= 2) {
            if (inv.consume(McItems::isPlankItem, 3) && inv.consume("stick", 2)) {
                inv.addItem(McItems.stack("wooden_pickaxe", 1));
            }
        }
        if (inv.findBestMeleeWeapon().method_7960() && inv.countPlanks() >= 2 && inv.count("stick") >= 1) {
            if (inv.consume(McItems::isPlankItem, 2) && inv.consume("stick", 1)) {
                inv.addItem(McItems.stack("wooden_sword", 1));
            }
        }
    }

    public static void craftStoneTier(HunterInventory inv) {
        if (inv.count("stick") < 4 && inv.countPlanks() >= 2 && inv.consume(McItems::isPlankItem, 2)) {
            inv.addItem(McItems.stack("stick", 4));
        }
        if (inv.getBestPickaxeTier() < 2 && inv.count("cobblestone") >= 3 && inv.count("stick") >= 2) {
            if (inv.consume("cobblestone", 3) && inv.consume("stick", 2)) {
                inv.addItem(McItems.stack("stone_pickaxe", 1));
            }
        }
        if (inv.count("cobblestone") >= 2 && inv.count("stick") >= 1
                && McItems.weaponScore(inv.findBestMeleeWeapon().method_7909()) < 6.5f) {
            if (inv.consume("cobblestone", 2) && inv.consume("stick", 1)) {
                inv.addItem(McItems.stack("stone_sword", 1));
            }
        }
        if (inv.findBestAxe().method_7960() && inv.count("cobblestone") >= 3 && inv.count("stick") >= 2) {
            if (inv.consume("cobblestone", 3) && inv.consume("stick", 2)) {
                inv.addItem(McItems.stack("stone_axe", 1));
            }
        }
    }

    public static void craftIronTier(HunterInventory inv) {
        int raw = inv.count("raw_iron");
        if (raw > 0 && inv.count("cobblestone") >= 8 && inv.consume("cobblestone", 8)) {
            inv.addItem(McItems.stack("furnace", 1));
        }
        if (raw > 0 && (inv.count("furnace") > 0) && (inv.countLogs() > 0 || inv.countPlanks() > 0 || inv.count("coal") > 0)) {
            int smelt = Math.min(raw, 4);
            boolean fueled = inv.consume("coal", 1) || inv.consume(McItems::isPlankItem, 2) || inv.consume(McItems::isLogItem, 1);
            if (fueled && inv.consume("raw_iron", smelt)) {
                inv.addItem(McItems.stack("iron_ingot", smelt));
            }
        }

        if (inv.count("stick") < 3 && inv.countPlanks() >= 2 && inv.consume(McItems::isPlankItem, 2)) {
            inv.addItem(McItems.stack("stick", 4));
        }
        if (inv.getBestPickaxeTier() < 3 && inv.count("iron_ingot") >= 3 && inv.count("stick") >= 2) {
            if (inv.consume("iron_ingot", 3) && inv.consume("stick", 2)) {
                inv.addItem(McItems.stack("iron_pickaxe", 1));
            }
        }
        if (inv.count("iron_ingot") >= 2 && inv.count("stick") >= 1
                && McItems.weaponScore(inv.findBestMeleeWeapon().method_7909()) < 8.5f) {
            if (inv.consume("iron_ingot", 2) && inv.consume("stick", 1)) {
                inv.addItem(McItems.stack("iron_sword", 1));
            }
        }
        if (!inv.hasShield() && inv.count("iron_ingot") >= 1 && inv.countPlanks() >= 6) {
            if (inv.consume("iron_ingot", 1) && inv.consume(McItems::isPlankItem, 6)) {
                inv.addItem(McItems.stack("shield", 1));
            }
        }
        if (!inv.hasEmptyBucket() && !inv.hasWaterBucket() && inv.count("iron_ingot") >= 3) {
            if (inv.consume("iron_ingot", 3)) {
                inv.addItem(McItems.stack("bucket", 1));
            }
        }
        if (inv.chest.method_7960() && inv.count("iron_ingot") >= 8 && inv.consume("iron_ingot", 8)) {
            inv.addItem(McItems.stack("iron_chestplate", 1));
        }
        if (inv.head.method_7960() && inv.count("iron_ingot") >= 5 && inv.consume("iron_ingot", 5)) {
            inv.addItem(McItems.stack("iron_helmet", 1));
        }
    }

    public static boolean hasPlacedCraftingTableNearby(HunterEntity entity, VirtualHunterRecord rec, long tick, int radius) {
        if (entity == null || entity.method_37908().method_8608()) return false;
        if (rec != null && tick - rec.lastTableCheckTick < 30) {
            return rec.cachedNearTable;
        }
        class_2338 c = entity.method_24515();
        class_2338.class_2339 m = new class_2338.class_2339();
        boolean found = false;
        outer:
        for (int dx = -radius; dx <= radius; dx += 2) {
            for (int dz = -radius; dz <= radius; dz += 2) {
                for (int dy = -2; dy <= 2; dy++) {
                    m.method_10103(c.method_10263() + dx, c.method_10264() + dy, c.method_10260() + dz);
                    if (entity.method_37908().method_8320(m).method_26204() == McItems.CRAFTING_TABLE) {
                        found = true;
                        break outer;
                    }
                }
            }
        }
        if (rec != null) {
            rec.lastTableCheckTick = tick;
            rec.cachedNearTable = found;
        }
        return found;
    }

    /** Fast O(chests in loaded chunks) scan instead of scanning thousands of air blocks! */
    public static class_2338 findNearestLootableChest(HunterEntity entity, SwarmBlackboard board, int radius) {
        if (!(entity.method_37908() instanceof class_3218 world)) return null;
        class_2338 c = entity.method_24515();
        int cx0 = c.method_10263() >> 4;
        int cz0 = c.method_10260() >> 4;
        double maxDistSq = radius * (double) radius;
        class_2338 best = null;
        double bestDist = Double.MAX_VALUE;

        for (int dcx = -1; dcx <= 1; dcx++) {
            for (int dcz = -1; dcz <= 1; dcz++) {
                class_2818 chunk = world.method_8497(cx0 + dcx, cz0 + dcz);
                if (chunk == null) continue;
                Map<class_2338, class_2586> map = chunk.method_12214();
                if (map.isEmpty()) continue;
                for (Map.Entry<class_2338, class_2586> entry : map.entrySet()) {
                    class_2586 be = entry.getValue();
                    if (!(be instanceof class_1263 inv) || inv.method_5442()) continue;
                    class_2338 p = entry.getKey();
                    long key = p.method_10063();
                    if (board.isChestEmptied(key)) continue;
                    double d = c.method_10262(p);
                    if (d <= maxDistSq && d < bestDist) {
                        bestDist = d;
                        best = p;
                    }
                }
            }
        }
        return best;
    }

    public static void lootChest(HunterEntity entity, VirtualHunterRecord rec, SwarmBlackboard board, class_2338 pos) {
        if (!(entity.method_37908() instanceof class_3218 world)) return;
        class_2586 be = world.method_8321(pos);
        if (!(be instanceof class_1263 chestInv)) {
            board.markChestEmptied(pos.method_10063());
            return;
        }
        int taken = 0;
        for (int i = 0; i < chestInv.method_5439(); i++) {
            class_1799 st = chestInv.method_5438(i);
            if (st.method_7960()) continue;
            if (isUsefulLoot(st)) {
                if (rec.inventory.addItem(st.method_7972())) {
                    chestInv.method_5447(i, class_1799.field_8037);
                    taken++;
                }
            }
        }
        chestInv.method_5431();
        if (taken == 0 || chestInv.method_5442()) {
            board.markChestEmptied(pos.method_10063());
        }
        rec.inventory.syncEquipmentToEntity(entity, null);
    }

    private static boolean isUsefulLoot(class_1799 st) {
        var it = st.method_7909();
        String id = McItems.itemId(it);
        return McItems.isSword(it) || McItems.isAxe(it) || McItems.isPickaxe(it) || McItems.isArmor(it)
                || McItems.isShield(it) || McItems.isBow(it) || McItems.isFood(it)
                || McItems.isPlaceableBuildingBlock(it) || McItems.isLogItem(it) || McItems.isPlankItem(it)
                || id.equals("arrow") || id.equals("ender_pearl") || id.equals("water_bucket") || id.equals("bucket")
                || id.equals("iron_ingot") || id.equals("diamond") || id.equals("coal") || id.equals("stick");
    }

    public static class_2338 findNearestStoneBlock(HunterEntity entity, SwarmBlackboard board, int radius, long tick) {
        if (!tryConsumeScanBudget(tick)) return null;
        return scanSinglePassBlock(entity, board, Math.min(radius, 9), tick, true);
    }

    public static class_2338 findNearestOreBlock(HunterEntity entity, SwarmBlackboard board, int radius, long tick) {
        if (!tryConsumeScanBudget(tick)) return null;
        return scanSinglePassBlock(entity, board, Math.min(radius, 8), tick, false);
    }

    private static class_2338 scanSinglePassBlock(HunterEntity entity, SwarmBlackboard board, int radius, long tick, boolean stoneMode) {
        class_2338 c = entity.method_24515();
        int hid = recIdOrEntity(entity);
        class_2338.class_2339 m = new class_2338.class_2339();
        int bestX = 0, bestY = 0, bestZ = 0;
        double bestDist = Double.MAX_VALUE;
        boolean found = false;

        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                for (int dy = -3; dy <= 3; dy++) {
                    m.method_10103(c.method_10263() + dx, c.method_10264() + dy, c.method_10260() + dz);
                    class_2248 blk = entity.method_37908().method_8320(m).method_26204();
                    boolean match = stoneMode ? McItems.isStoneBlock(blk) : McItems.isIronOreBlock(blk);
                    if (!match) continue;
                    double d = dx * dx + dy * dy + dz * dz;
                    if (d < bestDist && board.canReserve(m.method_10063(), hid, tick, 1)) {
                        bestDist = d;
                        bestX = m.method_10263();
                        bestY = m.method_10264();
                        bestZ = m.method_10260();
                        found = true;
                    }
                }
            }
        }
        if (found) {
            class_2338 chosen = new class_2338(bestX, bestY, bestZ);
            if (board.tryReserve(chosen.method_10063(), hid, tick, 1)) {
                return chosen;
            }
        }
        return null;
    }

    public static class_2338 findNearestTreeLog(HunterEntity entity, SwarmBlackboard board, int radius, long tick) {
        if (!tryConsumeScanBudget(tick)) return null;
        int r = Math.min(radius, 12);
        class_2338 c = entity.method_24515();
        int hid = recIdOrEntity(entity);
        class_2338.class_2339 m = new class_2338.class_2339();

        boolean found1 = false;
        int b1x = 0, b1y = 0, b1z = 0;
        double d1 = Double.MAX_VALUE;

        boolean found2 = false;
        int b2x = 0, b2y = 0, b2z = 0;
        double d2 = Double.MAX_VALUE;

        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                for (int dy = -2; dy <= 4; dy++) {
                    m.method_10103(c.method_10263() + dx, c.method_10264() + dy, c.method_10260() + dz);
                    class_2680 st = entity.method_37908().method_8320(m);
                    if (!McItems.isLogBlock(st)) continue;
                    if (!board.canReserve(m.method_10063(), hid, tick, 1)) continue;
                    long ck = SwarmBlackboard.treeClusterKey(m);
                    double dist = dx * dx + dy * dy + dz * dz;
                    if (dist < d1 && board.canReserve(ck, hid, tick, 1)) {
                        d1 = dist;
                        b1x = m.method_10263();
                        b1y = m.method_10264();
                        b1z = m.method_10260();
                        found1 = true;
                    } else if (!found1 && dist < d2 && board.canReserve(ck, hid, tick, 2)) {
                        d2 = dist;
                        b2x = m.method_10263();
                        b2y = m.method_10264();
                        b2z = m.method_10260();
                        found2 = true;
                    }
                }
            }
        }
        if (found1) {
            class_2338 chosen = new class_2338(b1x, b1y, b1z);
            board.tryReserve(chosen.method_10063(), hid, tick, 1);
            board.tryReserve(SwarmBlackboard.treeClusterKey(chosen), hid, tick, 1);
            return chosen;
        }
        if (found2) {
            class_2338 chosen = new class_2338(b2x, b2y, b2z);
            board.tryReserve(chosen.method_10063(), hid, tick, 1);
            board.tryReserve(SwarmBlackboard.treeClusterKey(chosen), hid, tick, 2);
            return chosen;
        }
        return null;
    }

    private static int recIdOrEntity(HunterEntity entity) {
        int id = entity.getHunterId();
        return id >= 0 ? id : entity.method_5628();
    }
}
