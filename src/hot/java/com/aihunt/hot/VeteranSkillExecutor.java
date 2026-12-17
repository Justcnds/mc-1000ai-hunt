package com.aihunt.hot;

import com.aihunt.shell.HunterEntity;
import net.minecraft.class_1268;
import net.minecraft.class_1667;
import net.minecraft.class_1683;
import net.minecraft.class_1747;
import net.minecraft.class_1792;
import net.minecraft.class_1799;
import net.minecraft.class_1937;
import net.minecraft.class_2248;
import net.minecraft.class_2338;
import net.minecraft.class_2350;
import net.minecraft.class_243;
import net.minecraft.class_2680;
import net.minecraft.class_3218;
import net.minecraft.class_3222;
import net.minecraft.class_3486;
import net.minecraft.server.MinecraftServer;

public final class VeteranSkillExecutor {

    public static void tickActiveHunter(MinecraftServer server, VirtualHunterPool pool, HunterEntity entity, VirtualHunterRecord rec,
                                        SwarmBlackboard board, AiHuntConfig cfg, ChallengeManager challenge, long tick) {
        if (cfg.freezeAi || !entity.method_5805()) {
            entity.method_5942().method_6340();
            entity.setActionFlags(0);
            return;
        }
        if (!(entity.method_37908() instanceof class_3218 world)) return;

        // Cooldowns & MLG water bucket recovery
        if (rec.bowCooldown > 0) rec.bowCooldown--;
        if (rec.pearlCooldown > 0) rec.pearlCooldown--;
        if (rec.blockCooldown > 0) rec.blockCooldown--;
        if (rec.pillarCooldown > 0) rec.pillarCooldown--;
        if (rec.noResourceCooldown > 0) rec.noResourceCooldown--;

        handleMlgWaterRecovery(world, entity, rec, tick);
        if (tryMlgWaterDrop(world, entity, rec, board, tick)) {
            return;
        }

        // Sync back entity state to record
        rec.dimension = world.method_27983();
        rec.x = entity.method_23317();
        rec.y = entity.method_23318();
        rec.z = entity.method_23321();
        rec.hp = entity.method_6032();

        // Select target: recent attacker -> nearby threat (<=20m) -> balanced squad assignment -> nearest
        class_3222 target = challenge.selectHunterTarget(server, entity, rec, cfg, tick);
        if (target == null) {
            entity.method_5942().method_6340();
            entity.setActionFlags(0);
            return;
        }

        boolean sameDim = target.method_37908().method_27983().equals(world.method_27983());
        if (sameDim) {
            board.reportPlayerSighting(world.method_27983(), target.method_5667(), target.method_23317(), target.method_23318(), target.method_23321(), tick);
        }

        // Restore responsive pursuit base attribute (0.34) & allow water swimming in navigation
        entity.method_5942().method_6354(true);
        var speedAttr = entity.method_5996(net.minecraft.class_5134.field_23719);
        if (speedAttr != null && Math.abs(speedAttr.method_6201() - 0.34) > 0.001) {
            speedAttr.method_6192(0.34);
        }

        // Prevent drowning: always float/swim to surface when submerged, break overhead ice if trapped beneath it
        if (entity.method_5799() || entity.method_5771()) {
            if (entity.method_5869() || entity.method_5861(class_3486.field_15517) > 0.35 || entity.method_5771()) {
                entity.method_5993().method_6233();
                if (entity.method_5869()) {
                    class_243 v = entity.method_18798();
                    entity.method_18800(v.field_1352, Math.max(v.field_1351, 0.14), v.field_1350);
                    class_2338 above = entity.method_24515().method_10086(2);
                    if (!board.isProtectedScaffold(above.method_10063(), tick) && isBreakableObstruction(world, above)) {
                        world.method_8650(above, false);
                    }
                }
            }
        }

        // Escape wall/leaf/scaffold suffocation cleanly by popping on top (never destroy teammate scaffolds)
        if (entity.method_5757()) {
            class_2338 base = entity.method_24515();
            boolean popped = false;
            for (int up = 1; up <= 3; up++) {
                class_2338 cand = base.method_10086(up);
                if (world.method_8320(cand).method_26215() && world.method_8320(cand.method_10084()).method_26215()) {
                    entity.method_5808(cand.method_10263() + 0.5, cand.method_10264() + 0.05, cand.method_10260() + 0.5,
                            entity.method_36454(), entity.method_36455());
                    popped = true;
                    break;
                }
            }
            if (!popped && tick % 5 == 0) {
                class_2338 headPos = base.method_10084();
                if (!board.isProtectedScaffold(headPos.method_10063(), tick) && isBreakableObstruction(world, headPos)) {
                    world.method_8650(headPos, false);
                }
                entity.method_5993().method_6233();
            }
        }

        // Handle Water Refill if carrying empty bucket & standing near water
        if (rec.inventory.hasEmptyBucket() && !rec.inventory.hasWaterBucket() && (tick + rec.hunterId) % 30 == 0) {
            tryFillWaterBucket(world, entity, rec);
        }

        // Tactical Eating when low HP
        if (entity.method_6032() <= 9.5f && !rec.inventory.findFood().method_7960()) {
            performTacticalEat(entity, rec, target);
            return;
        } else {
            rec.eatingTicks = 0;
        }

        double distSq = sameDim ? entity.method_5858(target) : 10000.0;
        double dist = Math.sqrt(distSq);

        // Distant LOD AI tick throttling (> 24 blocks away on ground): saves CPU for client rendering without visual difference
        if (dist > 24.0 && entity.method_24828() && rec.currentTaskPos == null && tick >= rec.retaliateUntilTick && (tick + rec.hunterId) % 3 != 0) {
            return;
        }

        // Stuck detection every 20 ticks
        boolean pathBlocked = false;
        if (tick % 20 == (rec.hunterId % 20)) {
            double movedSq = (rec.x - rec.lastCheckX) * (rec.x - rec.lastCheckX)
                    + (rec.y - rec.lastCheckY) * (rec.y - rec.lastCheckY)
                    + (rec.z - rec.lastCheckZ) * (rec.z - rec.lastCheckZ);
            rec.lastCheckX = rec.x;
            rec.lastCheckY = rec.y;
            rec.lastCheckZ = rec.z;
            if (movedSq < 0.35 && dist > 3.2) {
                rec.stuckTicks += 20;
            } else {
                rec.stuckTicks = Math.max(0, rec.stuckTicks - 10);
            }
        }
        pathBlocked = rec.stuckTicks >= 40;

        // Cross-dim portal transfer check
        if (!sameDim && cfg.portalChasing) {
            DimensionChaser.tryChaseThroughDimension(server, pool, entity, rec, board, target, tick);
        }

        HtnGoalPlanner.GoalType goal = HtnGoalPlanner.chooseGoal(
                entity, rec, board, cfg, dist, pathBlocked, !sameDim, tick);
        rec.currentGoal = goal.name();

        int flags = 0;
        if (rec.inventory.hasShield() && sameDim && dist < 5.0 && isPlayerThreatening(target)) {
            flags |= HunterEntity.FLAG_BLOCKING;
        }

        switch (goal) {
            case LOOT_CHEST -> executeChestLoot(world, entity, rec, board, tick);
            case PLACE_CRAFTING_TABLE -> executePlaceCraftingTable(world, entity, rec);
            case GATHER_WOOD -> {
                if (!executeMineResource(world, entity, rec, board, tick, true, false)) {
                    flags |= executeHuntPlayer(world, entity, rec, board, cfg, target, dist, pathBlocked, tick);
                }
            }
            case MINE_STONE -> {
                if (!executeMineResource(world, entity, rec, board, tick, false, false)) {
                    flags |= executeHuntPlayer(world, entity, rec, board, cfg, target, dist, pathBlocked, tick);
                }
            }
            case MINE_IRON -> {
                if (!executeMineResource(world, entity, rec, board, tick, false, true)) {
                    flags |= executeHuntPlayer(world, entity, rec, board, cfg, target, dist, pathBlocked, tick);
                }
            }
            case CHASE_PORTAL -> executePortalChase(world, entity, rec, board, target, tick);
            case HUNT_PLAYER -> flags |= executeHuntPlayer(world, entity, rec, board, cfg, target, dist, pathBlocked, tick);
        }

        if (entity.method_5624()) {
            flags |= HunterEntity.FLAG_SPRINTING;
        }
        entity.setActionFlags(flags);
    }

    private static boolean tryMlgWaterDrop(class_3218 world, HunterEntity entity, VirtualHunterRecord rec,
                                           SwarmBlackboard board, long tick) {
        if (entity.method_24828() || entity.method_5799()) return false;
        if (world.method_27983().equals(class_1937.field_25180)) return false;
        class_243 vel = entity.method_18798();
        if (vel.field_1351 > -0.45) return false;
        if (!rec.inventory.hasWaterBucket()) return false;

        class_2338 feet = entity.method_24515();
        int lookAhead = Math.min(4, Math.max(2, (int) Math.ceil(-vel.field_1351) + 1));
        class_2338 placePos = null;
        float projectedFall = entity.field_6017;
        for (int d = 1; d <= lookAhead; d++) {
            class_2338 below = feet.method_10087(d);
            if (!world.method_8320(below).method_26220(world, below).method_1110()) {
                projectedFall = entity.field_6017 + (d - 1.0f);
                class_2338 candidate = below.method_10084();
                if (world.method_8320(candidate).method_26220(world, candidate).method_1110()) {
                    placePos = candidate;
                }
                break;
            }
        }
        // Only trigger MLG water when actual projected fall height (> 3.25 blocks) would cause fall damage!
        if (placePos == null || projectedFall <= 3.25f) return false;

        // Never place water if water already exists nearby (prevents 2x2 infinite water sources!)
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                class_2338 check = placePos.method_10069(dx, 0, dz);
                if (world.method_8320(check).method_26227().method_15767(class_3486.field_15517)) {
                    entity.field_6017 = 0.0f;
                    return false;
                }
            }
        }

        entity.method_5988().method_6230(placePos.method_10263() + 0.5, placePos.method_10264(), placePos.method_10260() + 0.5, 60f, 60f);
        world.method_8652(placePos, McItems.WATER.method_9564(), 3);
        rec.inventory.replaceFirst("water_bucket", McItems.stack("bucket", 1));
        rec.inventory.syncEquipmentToEntity(entity, null);
        entity.field_6017 = 0.0f;
        rec.mlgWaterPos = placePos;
        // 4-tick guaranteed pickup (< 5-tick vanilla water spread, so water never spreads or floods!)
        long pickupTick = tick + 4;
        rec.mlgPickupTick = (int) pickupTick;
        board.registerMlgWater(world.method_27983(), placePos, rec.hunterId, pickupTick);
        return true;
    }

    private static void handleMlgWaterRecovery(class_3218 world, HunterEntity entity, VirtualHunterRecord rec, long tick) {
        if (rec.mlgWaterPos != null && tick >= rec.mlgPickupTick) {
            if (world.method_8320(rec.mlgWaterPos).method_26204() == McItems.WATER) {
                world.method_8652(rec.mlgWaterPos, McItems.AIR.method_9564(), 3);
            }
            if (rec.inventory.hasEmptyBucket()) {
                rec.inventory.replaceFirst("bucket", McItems.stack("water_bucket", 1));
                rec.inventory.syncEquipmentToEntity(entity, null);
            }
            rec.mlgWaterPos = null;
        }
    }

    private static void tryFillWaterBucket(class_3218 world, HunterEntity entity, VirtualHunterRecord rec) {
        class_2338 c = entity.method_24515();
        class_2338.class_2339 m = new class_2338.class_2339();
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                for (int dy = -2; dy <= 1; dy++) {
                    m.method_10103(c.method_10263() + dx, c.method_10264() + dy, c.method_10260() + dz);
                    if (world.method_8320(m).method_26227().method_15767(class_3486.field_15517)) {
                        rec.inventory.replaceFirst("bucket", McItems.stack("water_bucket", 1));
                        rec.inventory.syncEquipmentToEntity(entity, null);
                        return;
                    }
                }
            }
        }
    }

    private static void performTacticalEat(HunterEntity entity, VirtualHunterRecord rec, class_3222 threat) {
        class_1799 food = rec.inventory.findFood();
        rec.inventory.syncEquipmentToEntity(entity, food);
        entity.setActionFlags(HunterEntity.FLAG_EATING);

        // Move away gently behind cover if threat is near
        if (threat != null && threat.method_37908() == entity.method_37908()) {
            double dx = entity.method_23317() - threat.method_23317();
            double dz = entity.method_23321() - threat.method_23321();
            double len = Math.max(0.1, Math.hypot(dx, dz));
            entity.method_5942().method_6337(
                    entity.method_23317() + (dx / len) * 6.0,
                    entity.method_23318(),
                    entity.method_23321() + (dz / len) * 6.0,
                    1.0
            );
        }

        rec.eatingTicks++;
        if (rec.eatingTicks >= 24) {
            int healAmt = Math.max(4, McItems.foodNutrition(food.method_7909()));
            String foodId = McItems.itemId(food.method_7909());
            rec.inventory.consume(foodId, 1);
            entity.method_6025((float) healAmt);
            rec.eatingTicks = 0;
            rec.inventory.syncEquipmentToEntity(entity, null);
        }
    }

    private static void executeChestLoot(class_3218 world, HunterEntity entity, VirtualHunterRecord rec, SwarmBlackboard board, long tick) {
        class_2338 chestPos = HtnGoalPlanner.findNearestLootableChest(entity, board, 10);
        if (chestPos == null) return;
        double d = Math.sqrt(entity.method_5649(chestPos.method_10263() + 0.5, chestPos.method_10264() + 0.5, chestPos.method_10260() + 0.5));
        if (d > 2.6) {
            moveAndJump(world, entity, rec, chestPos.method_10263() + 0.5, chestPos.method_10264(), chestPos.method_10260() + 0.5, 0.90, true);
        } else {
            entity.method_5988().method_6230(chestPos.method_10263() + 0.5, chestPos.method_10264() + 0.5, chestPos.method_10260() + 0.5, 45f, 45f);
            entity.method_6104(class_1268.field_5808);
            HtnGoalPlanner.lootChest(entity, rec, board, chestPos);
        }
    }

    private static void executePlaceCraftingTable(class_3218 world, HunterEntity entity, VirtualHunterRecord rec) {
        class_2338 spot = entity.method_24515().method_10093(class_2350.field_11034);
        if (!world.method_8320(spot).method_26215()) {
            spot = entity.method_24515().method_10078();
        }
        if (world.method_8320(spot).method_26215() && rec.inventory.consume("crafting_table", 1)) {
            world.method_8652(spot, McItems.CRAFTING_TABLE.method_9564(), 3);
            entity.method_6104(class_1268.field_5808);
            HtnGoalPlanner.tryCraftProgressions(entity, rec, world.method_8510());
            rec.inventory.syncEquipmentToEntity(entity, null);
        }
    }

    private static boolean executeMineResource(class_3218 world, HunterEntity entity, VirtualHunterRecord rec, SwarmBlackboard board,
                                               long tick, boolean woodMode, boolean ironMode) {
        class_2338 target = rec.currentTaskPos;
        if (target != null && rec.stuckTicks >= 40) {
            board.releaseReservation(target.method_10063(), rec.hunterId);
            if (woodMode) board.releaseReservation(SwarmBlackboard.treeClusterKey(target), rec.hunterId);
            rec.currentTaskPos = null;
            rec.cachedGoal = HtnGoalPlanner.GoalType.HUNT_PLAYER;
            rec.noResourceCooldown = 80;
            return false;
        }
        if (target == null || world.method_8320(target).method_26215()) {
            if (target != null) {
                board.releaseReservation(target.method_10063(), rec.hunterId);
                if (woodMode) board.releaseReservation(SwarmBlackboard.treeClusterKey(target), rec.hunterId);
            }
            rec.breakTicks = 0;
            if (woodMode) {
                target = HtnGoalPlanner.findNearestTreeLog(entity, board, 12, tick);
            } else if (ironMode) {
                target = HtnGoalPlanner.findNearestOreBlock(entity, board, 8, tick);
            } else {
                target = HtnGoalPlanner.findNearestStoneBlock(entity, board, 9, tick);
            }
            rec.currentTaskPos = target;
            if (target == null) {
                rec.noResourceCooldown = 40;
                rec.cachedGoal = HtnGoalPlanner.GoalType.HUNT_PLAYER;
                return false;
            }
        }

        double dist = Math.sqrt(entity.method_5649(target.method_10263() + 0.5, target.method_10264() + 0.5, target.method_10260() + 0.5));
        if (dist > 4.5) {
            moveAndJump(world, entity, rec, target.method_10263() + 0.5, target.method_10264(), target.method_10260() + 0.5, 0.88, true);
        } else {
            entity.method_5942().method_6340();
            progressivelyBreakBlock(world, entity, rec, target, true);
            if (world.method_8320(target).method_26215()) {
                board.releaseReservation(target.method_10063(), rec.hunterId);
                if (woodMode) board.releaseReservation(SwarmBlackboard.treeClusterKey(target), rec.hunterId);
                rec.currentTaskPos = null;
            }
        }
        return true;
    }

    private static void executePortalChase(class_3218 world, HunterEntity entity, VirtualHunterRecord rec,
                                           SwarmBlackboard board, class_3222 target, long tick) {
        SwarmBlackboard.PortalLink portal = board.getPortal(world.method_27983(), target.method_37908().method_27983());
        class_2338 dest = portal != null ? portal.pos() : DimensionChaser.findNearbyPortal(world, entity.method_24515(), 24);
        if (dest != null) {
            moveAndJump(world, entity, rec, dest.method_10263() + 0.5, dest.method_10264(), dest.method_10260() + 0.5, 0.95, true);
        } else {
            // Move toward last player sighting in current dimension
            SwarmBlackboard.Sighting s = board.getSighting(world.method_27983());
            if (s != null) {
                moveAndJump(world, entity, rec, s.x(), s.y(), s.z(), 0.95, true);
            }
        }
    }

    private static int executeHuntPlayer(class_3218 world, HunterEntity entity, VirtualHunterRecord rec, SwarmBlackboard board,
                                         AiHuntConfig cfg, class_3222 target, double dist, boolean pathBlocked, long tick) {
        int extraFlags = 0;

        // 1. Ender pearl across chasms or fleeing targets
        if (cfg.aiSkillLevel >= 3 && dist > 20.0 && dist < 44.0 && rec.pearlCooldown == 0
                && rec.inventory.consume("ender_pearl", 1)) {
            class_1683 pearl = new class_1683(world, entity);
            double dx = target.method_23317() - entity.method_23317();
            double dy = (target.method_23318() + 1.0) - (entity.method_23318() + 1.5);
            double dz = target.method_23321() - entity.method_23321();
            pearl.method_7485(dx, dy + Math.hypot(dx, dz) * 0.18, dz, 1.5f, 1.0f);
            world.method_8649(pearl);
            rec.pearlCooldown = 120;
            entity.method_6104(class_1268.field_5808);
        }

        // 2. Ranged Bow fire when carrying bow + arrows at mid-range
        class_1799 bow = rec.inventory.findBow();
        if (cfg.aiSkillLevel >= 2 && !bow.method_7960() && rec.inventory.count("arrow") > 0 && dist > 11.0 && dist < 30.0) {
            extraFlags |= HunterEntity.FLAG_BOW_AIM;
            rec.inventory.syncEquipmentToEntity(entity, bow);
            entity.method_5988().method_6226(target, 40f, 40f);
            if (rec.bowCooldown == 0 && entity.method_6057(target)) {
                rec.inventory.consume("arrow", 1);
                class_1667 arrow = new class_1667(world, entity, McItems.stack("arrow", 1));
                double dx = target.method_23317() - entity.method_23317();
                double dy = (target.method_23318() + 1.1) - (entity.method_23318() + 1.5);
                double dz = target.method_23321() - entity.method_23321();
                arrow.method_7485(dx, dy + Math.hypot(dx, dz) * 0.2, dz, 1.65f, 2.5f);
                world.method_8649(arrow);
                entity.method_6104(class_1268.field_5808);
                rec.bowCooldown = 30;
            }
        }

        // 3. Veteran anti-tower climbing / digging BEFORE normal horizontal moveAndJump
        double dyToTarget = target.method_23318() - entity.method_23318();
        double hDistToTarget = Math.hypot(target.method_23317() - entity.method_23317(), target.method_23321() - entity.method_23321());
        if (cfg.aiSkillLevel >= 2 && dyToTarget > 2.0 && hDistToTarget < 12.0) {
            int blocks = rec.inventory.countBuildingBlocks();
            int neededStack = Math.min(16, (int) Math.ceil(dyToTarget) + 3);
            if (blocks == 0) rec.gatheringScaffold = true;
            else if (blocks >= neededStack) rec.gatheringScaffold = false;

            if (rec.gatheringScaffold) {
                // Option 1: 1/4 of close AIs undercut player's own tower base
                if (hDistToTarget < 3.4 && (rec.hunterId % 4 == 0)) {
                    class_2338 ob = findBlockingBlockAhead(world, entity, target, board, tick);
                    if (ob != null) {
                        progressivelyBreakBlock(world, entity, rec, ob, true);
                        extraFlags |= HunterEntity.FLAG_MINING;
                        return extraFlags;
                    }
                }
                // Option 2: Gather a stack of blocks from shallow surface/hillside away from the tower base
                if (rec.scaffoldDigPos == null || world.method_8320(rec.scaffoldDigPos).method_26215()
                        || board.isProtectedScaffold(rec.scaffoldDigPos.method_10063(), tick)) {
                    rec.scaffoldDigPos = findNearbyScaffoldBlock(world, entity, target, board, tick);
                }
                if (rec.scaffoldDigPos != null) {
                    double dd = Math.sqrt(entity.method_5649(
                            rec.scaffoldDigPos.method_10263() + 0.5,
                            rec.scaffoldDigPos.method_10264() + 0.5,
                            rec.scaffoldDigPos.method_10260() + 0.5));
                    if (dd > 4.2) {
                        moveAndJump(world, entity, rec, rec.scaffoldDigPos.method_10263() + 0.5,
                                rec.scaffoldDigPos.method_10264(), rec.scaffoldDigPos.method_10260() + 0.5, 0.9, true);
                    } else {
                        entity.method_5942().method_6340();
                        progressivelyBreakBlock(world, entity, rec, rec.scaffoldDigPos, true);
                        if (world.method_8320(rec.scaffoldDigPos).method_26215()) {
                            board.releaseReservation(rec.scaffoldDigPos.method_10063(), rec.hunterId);
                            rec.scaffoldDigPos = null;
                        }
                        extraFlags |= HunterEntity.FLAG_MINING;
                    }
                    return extraFlags;
                } else if (blocks > 0) {
                    rec.gatheringScaffold = false;
                }
            } else if (blocks > 0 && hDistToTarget < 6.8) {
                // Actively pillaring up: DO NOT run horizontal moveAndJump so we stay centered and climb all the way up!
                entity.method_5942().method_6340();
                entity.method_5962().method_6239(entity.method_23317(), entity.method_23318(), entity.method_23321(), 0.0);
                entity.method_18800(0, entity.method_18798().field_1351, 0);
                if (rec.pillarCooldown == 0) {
                    tryPillarUp(world, entity, rec, board, tick);
                }
                return extraFlags;
            }
        } else {
            rec.gatheringScaffold = false;
            rec.scaffoldDigPos = null;
        }

        // 4. Normal movement with realistic PvP melee spacing (~2.3-3.0 blocks instead of hugging face-to-face)
        double speed = cfg.aiSkillLevel >= 3 ? 0.95 : (cfg.aiSkillLevel == 2 ? 0.88 : 0.78);
        boolean combatSpaced = false;
        if (hDistToTarget <= 3.05 && Math.abs(dyToTarget) < 2.2 && entity.method_6057(target)) {
            double safeUx = hDistToTarget > 0.05 ? (entity.method_23317() - target.method_23317()) / hDistToTarget : Math.cos(rec.hunterId);
            double safeUz = hDistToTarget > 0.05 ? (entity.method_23321() - target.method_23321()) / hDistToTarget : Math.sin(rec.hunterId);
            double strafeSign = (((tick / 35L) + rec.hunterId) % 2 == 0) ? 1.0 : -1.0;
            // Ring point 2.65 blocks out from target + gentle lateral PvP strafe
            double moveX = target.method_23317() + safeUx * 2.65 + (-safeUz) * strafeSign * 1.1;
            double moveZ = target.method_23321() + safeUz * 2.65 + (safeUx) * strafeSign * 1.1;
            class_2338 destBelow = class_2338.method_49637(moveX, entity.method_23318() - 1.0, moveZ);
            boolean safeGround = !world.method_8320(destBelow).method_26220(world, destBelow).method_1110()
                    || !world.method_8320(destBelow.method_10074()).method_26220(world, destBelow.method_10074()).method_1110();
            if (safeGround) {
                double moveSpeed = hDistToTarget < 2.15 ? 0.78 : 0.72;
                entity.method_5728(false);
                entity.method_5962().method_6239(moveX, target.method_23318(), moveZ, moveSpeed);
            } else {
                entity.method_5942().method_6340();
            }
            entity.method_5988().method_6226(target, 60f, 60f);
            combatSpaced = true;
        } else {
            moveAndJump(world, entity, rec, target.method_23317(), target.method_23318(), target.method_23321(), speed, cfg.aiSkillLevel >= 2);
        }

        if (!combatSpaced && cfg.aiSkillLevel >= 2 && dist > 2.2 && rec.inventory.countBuildingBlocks() > 0) {
            tryPlaceBridgeBlock(world, entity, rec, target, board, tick);
        }

        // Dig/breach obstructing block if stuck (never AI teammate scaffolds)
        if (!combatSpaced && pathBlocked && dist > 2.6) {
            class_2338 ob = findBlockingBlockAhead(world, entity, target, board, tick);
            if (ob != null) {
                progressivelyBreakBlock(world, entity, rec, ob, false);
                extraFlags |= HunterEntity.FLAG_MINING;
                return extraFlags;
            }
        }

        // 5. Melee Attack (with Axe shield-disable + player-like 3.3 center reach)
        if (dist <= 3.3) {
            entity.method_5988().method_6226(target, 60f, 60f);
            boolean playerBlocking = isPlayerBlocking(target);
            class_1799 axe = rec.inventory.findBestAxe();
            class_1799 chosen = (playerBlocking && !axe.method_7960()) ? axe : rec.inventory.findBestMeleeWeapon();
            rec.inventory.syncEquipmentToEntity(entity, chosen);

            if ((tick + rec.hunterId) % 12 == 0) {
                entity.method_6104(class_1268.field_5808);
                if (playerBlocking && !axe.method_7960()) {
                    target.method_7284(true); // Axe shield break!
                }
                entity.method_6121(target);
            }
        } else if ((extraFlags & HunterEntity.FLAG_BOW_AIM) == 0) {
            rec.inventory.syncEquipmentToEntity(entity, null);
        }
        return extraFlags;
    }

    private static void moveAndJump(class_3218 world, HunterEntity entity, VirtualHunterRecord rec,
                                    double tx, double ty, double tz, double speed, boolean sprintJump) {
        entity.method_5728(sprintJump);
        long now = world.method_8510();
        if ((now + rec.hunterId) % 3 == 0) {
            entity.method_5988().method_6230(tx, ty + 1.2, tz, 45f, 45f);
        }

        double dx = tx - entity.method_23317();
        double dz = tz - entity.method_23321();
        double dy = ty - entity.method_23318();
        double hDist = Math.hypot(dx, dz);
        class_243 vel = entity.method_18798();
        if (hDist <= 22.0 && Math.abs(dy) < 2.2) {
            entity.method_5962().method_6239(tx, ty, tz, speed);
        } else {
            if ((now + rec.hunterId) % 14 == 0 || entity.method_5942().method_6357()) {
                entity.method_5942().method_6337(tx, ty, tz, speed);
            }
            double hSpeedSq = vel.field_1352 * vel.field_1352 + vel.field_1350 * vel.field_1350;
            if (entity.method_5942().method_6357() || hSpeedSq < 0.004) {
                entity.method_5962().method_6239(tx, ty, tz, speed);
            }
        }

        if (hDist < 0.2) return;
        double ux = dx / hDist;
        double uz = dz / hDist;

        if (entity.method_24828()) {
            boolean stepAhead = isStepOrGapAhead(world, entity, tx, tz);
            boolean shouldStrideJump = sprintJump && hDist > 6.5 && (now + rec.hunterId) % 24 == 0;
            if (stepAhead || shouldStrideJump) {
                entity.method_5993().method_6233();
                // Player-paced sprint-jump horizontal burst
                double burst = sprintJump ? 0.12 : 0.06;
                double nx = Math.max(-0.31, Math.min(0.31, vel.field_1352 + ux * burst));
                double nz = Math.max(-0.31, Math.min(0.31, vel.field_1350 + uz * burst));
                entity.method_18800(nx, 0.42, nz);
            }
        } else if (!entity.method_5799() && !entity.method_5771()) {
            // Maintain crisp forward air momentum capped slightly under peak player sprint-jump
            double airAccel = sprintJump ? 0.014 : 0.009;
            double nx = vel.field_1352 + ux * airAccel;
            double nz = vel.field_1350 + uz * airAccel;
            double hMag = Math.hypot(nx, nz);
            double cap = sprintJump ? 0.29 : 0.24;
            if (hMag > cap) {
                nx = (nx / hMag) * cap;
                nz = (nz / hMag) * cap;
            }
            double ny = vel.field_1351 < 0 ? vel.field_1351 - 0.018 : vel.field_1351;
            entity.method_18800(nx, ny, nz);
        } else {
            // Active sprint-swimming propulsion across rivers/oceans + climb onto shoreline
            entity.method_5993().method_6233();
            double swimAccel = 0.026;
            double nx = vel.field_1352 + ux * swimAccel;
            double nz = vel.field_1350 + uz * swimAccel;
            double hMag = Math.hypot(nx, nz);
            double maxSwim = 0.22;
            if (hMag > maxSwim) {
                nx = (nx / hMag) * maxSwim;
                nz = (nz / hMag) * maxSwim;
            }
            double ny = entity.method_5869() ? Math.max(vel.field_1351, 0.15) : vel.field_1351;
            entity.method_18800(nx, ny, nz);
        }
    }

    private static boolean isStepOrGapAhead(class_3218 world, HunterEntity entity, double tx, double tz) {
        double dx = tx - entity.method_23317();
        double dz = tz - entity.method_23321();
        double len = Math.hypot(dx, dz);
        if (len < 0.2) return false;
        double ux = dx / len;
        double uz = dz / len;
        class_2338 aheadFeet = class_2338.method_49637(entity.method_23317() + ux * 1.1, entity.method_23318(), entity.method_23321() + uz * 1.1);
        boolean solidFront = !world.method_8320(aheadFeet).method_26220(world, aheadFeet).method_1110();
        if (solidFront) {
            return world.method_8320(aheadFeet.method_10084()).method_26220(world, aheadFeet.method_10084()).method_1110();
        }
        class_2338 aheadBelow = aheadFeet.method_10074();
        return len > 2.5 && world.method_8320(aheadBelow).method_26220(world, aheadBelow).method_1110();
    }

    private static void tryPlaceBridgeBlock(class_3218 world, HunterEntity entity, VirtualHunterRecord rec,
                                            class_3222 target, SwarmBlackboard board, long tick) {
        if (!entity.method_24828() && entity.method_18798().field_1351 < -0.25) return;
        double dx = target.method_23317() - entity.method_23317();
        double dz = target.method_23321() - entity.method_23321();
        double len = Math.hypot(dx, dz);
        if (len < 0.5) return;
        class_2338 belowAhead = class_2338.method_49637(
                entity.method_23317() + (dx / len) * 0.9,
                entity.method_23318() - 0.5,
                entity.method_23321() + (dz / len) * 0.9
        );
        class_2680 st = world.method_8320(belowAhead);
        class_2338 twoBelow = belowAhead.method_10074();
        boolean needsBridge = st.method_26220(world, belowAhead).method_1110()
                && (entity.method_23318() >= target.method_23318() - 1.5
                || world.method_8320(twoBelow).method_26220(world, twoBelow).method_1110());
        if (needsBridge || st.method_26227().method_15767(class_3486.field_15518)) {
            class_1792 blockItem = rec.inventory.consumeOneBuildingBlock();
            if (blockItem instanceof class_1747 bi) {
                rec.inventory.syncEquipmentToEntity(entity, new class_1799(blockItem));
            world.method_8652(belowAhead, bi.method_7711().method_9564(), 3);
            board.markProtectedScaffold(belowAhead.method_10063(), tick);
            liftOverlappingHunters(world, belowAhead);
            entity.method_6104(class_1268.field_5808);
            }
        }
    }

    private static boolean tryPillarUp(class_3218 world, HunterEntity entity, VirtualHunterRecord rec,
                                       SwarmBlackboard board, long tick) {
        class_2338 feet = entity.method_24515();
        class_2338 aboveHead = feet.method_10086(2);
        if (!world.method_8320(aboveHead).method_26215()) {
            if (board.isProtectedScaffold(aboveHead.method_10063(), tick)) {
                return false; // Don't destroy a teammate's overhead bridge/pillar
            }
            progressivelyBreakBlock(world, entity, rec, aboveHead, false);
            return true;
        }
        class_1792 blockItem = rec.inventory.consumeOneBuildingBlock();
        if (blockItem instanceof class_1747 bi) {
            entity.method_5942().method_6340();
            rec.inventory.syncEquipmentToEntity(entity, new class_1799(blockItem));
            world.method_8652(feet, bi.method_7711().method_9564(), 3);
            board.markProtectedScaffold(feet.method_10063(), tick);
            liftOverlappingHunters(world, feet);
            entity.method_18800(0, 0.08, 0);
            entity.method_5808(feet.method_10263() + 0.5, feet.method_10264() + 1.02, feet.method_10260() + 0.5, entity.method_36454(), 80f);
            entity.method_6104(class_1268.field_5808);
            rec.pillarCooldown = 7;
            rec.stuckTicks = 0;
            return true;
        }
        return false;
    }

    private static void liftOverlappingHunters(class_3218 world, class_2338 placedPos) {
        net.minecraft.class_238 box = new net.minecraft.class_238(placedPos);
        for (HunterEntity other : world.method_18023(com.aihunt.shell.AiHuntBridge.HUNTER_TYPE, box, e -> true)) {
            if (other.method_23318() < placedPos.method_10264() + 0.95) {
                other.method_5808(other.method_23317(), placedPos.method_10264() + 1.02, other.method_23321(),
                        other.method_36454(), other.method_36455());
            }
        }
    }

    private static class_2338 findNearbyScaffoldBlock(class_3218 world, HunterEntity entity, class_3222 target,
                                                      SwarmBlackboard board, long tick) {
        class_2338 c = entity.method_24515();
        int hid = entity.getHunterId() >= 0 ? entity.getHunterId() : entity.method_5628();
        class_2338.class_2339 m = new class_2338.class_2339();
        int bx = 0, by = 0, bz = 0;
        double bestDist = Double.MAX_VALUE;
        boolean found = false;
        int minAllowedY = world.method_8624(net.minecraft.class_2902.class_2903.field_13203, c.method_10263(), c.method_10260()) - 2;

        for (int dx = -8; dx <= 8; dx++) {
            for (int dz = -8; dz <= 8; dz++) {
                // Prefer hillside/side blocks (dy = 0 or shallow top layer dy = -1), never dig deep quarry pits
                for (int dy = 0; dy >= -1; dy--) {
                    int wx = c.method_10263() + dx;
                    int wy = c.method_10264() + dy;
                    int wz = c.method_10260() + dz;
                    if (wy < minAllowedY) continue;
                    // Never mine right under the base of the player's tower (3.5 blocks) so teammates don't fall into holes
                    double distFromTowerSq = (wx - target.method_23317()) * (wx - target.method_23317())
                            + (wz - target.method_23321()) * (wz - target.method_23321());
                    if (distFromTowerSq < 12.25) continue;

                    m.method_10103(wx, wy, wz);
                    long key = m.method_10063();
                    if (board.isProtectedScaffold(key, tick)) continue;
                    class_2680 st = world.method_8320(m);
                    if (st.method_26215() || st.method_26214(world, m) < 0) continue;
                    if (!st.method_26227().method_15769()) continue;
                    if (dx == 0 && dz == 0 && dy < 0) continue;
                    if (!st.method_26234(world, m)) continue;
                    if (st.method_26220(world, m).method_1110()) continue;
                    // Check block has air on top (only skim top surface layer, never bore deeper!)
                    class_2338 above = m.method_10084();
                    if (dy < 0 && !world.method_8320(above).method_26215()) continue;

                    double d = dx * dx + dy * dy + dz * dz + (dy == 0 ? 0.0 : 4.0);
                    if (d < bestDist && board.canReserve(key, hid, tick, 1)) {
                        bestDist = d;
                        bx = wx;
                        by = wy;
                        bz = wz;
                        found = true;
                    }
                }
            }
        }
        if (found) {
            class_2338 pos = new class_2338(bx, by, bz);
            board.tryReserve(pos.method_10063(), hid, tick, 1);
            return pos;
        }
        return null;
    }

    private static class_2338 findBlockingBlockAhead(class_3218 world, HunterEntity entity, class_3222 target,
                                                      SwarmBlackboard board, long tick) {
        double dx = target.method_23317() - entity.method_23317();
        double dz = target.method_23321() - entity.method_23321();
        double len = Math.max(0.1, Math.hypot(dx, dz));
        double ux = dx / len;
        double uz = dz / len;

        // Check eye-height then feet-height block directly ahead (skip AI teammate scaffolds!)
        class_2338 eyeAhead = class_2338.method_49637(entity.method_23317() + ux * 1.15, entity.method_23318() + 1.2, entity.method_23321() + uz * 1.15);
        if (!board.isProtectedScaffold(eyeAhead.method_10063(), tick) && isBreakableObstruction(world, eyeAhead)) return eyeAhead;
        class_2338 feetAhead = eyeAhead.method_10074();
        if (!board.isProtectedScaffold(feetAhead.method_10063(), tick) && isBreakableObstruction(world, feetAhead)) return feetAhead;
        return null;
    }

    private static boolean isBreakableObstruction(class_3218 world, class_2338 pos) {
        class_2680 st = world.method_8320(pos);
        if (st.method_26215()) return false;
        float h = st.method_26214(world, pos);
        return h >= 0 && h < 45.0f && !st.method_26220(world, pos).method_1110();
    }

    private static void progressivelyBreakBlock(class_3218 world, HunterEntity entity, VirtualHunterRecord rec,
                                                class_2338 pos, boolean collectDrop) {
        class_2680 state = world.method_8320(pos);
        if (state.method_26215()) return;
        float hardness = state.method_26214(world, pos);
        if (hardness < 0) return; // bedrock / unbreakable

        class_1799 tool = chooseBestToolForBlock(rec.inventory, state);
        rec.inventory.syncEquipmentToEntity(entity, tool);
        entity.method_5988().method_6230(pos.method_10263() + 0.5, pos.method_10264() + 0.5, pos.method_10260() + 0.5, 45f, 45f);

        float speedMult = tool.method_7960() ? 1.0f : Math.max(1.0f, tool.method_7924(state));
        int requiredTicks = Math.max(4, Math.round((hardness * 16.0f) / speedMult));

        rec.breakTicks++;
        if (rec.breakTicks % 5 == 0) {
            entity.method_6104(class_1268.field_5808);
        }
        int stage = Math.min(9, (rec.breakTicks * 10) / requiredTicks);
        world.method_8474(entity.method_5628(), pos, stage);

        if (rec.breakTicks >= requiredTicks) {
            String blockId = McItems.blockId(state.method_26204());
            world.method_8474(entity.method_5628(), pos, -1);
            world.method_8650(pos, !collectDrop);
            rec.breakTicks = 0;
            rec.stuckTicks = 0;
            if (collectDrop) {
                grantSimulatedBlockDrop(rec.inventory, state, blockId);
                HtnGoalPlanner.tryCraftProgressions(entity, rec, world.method_8510());
            } else {
                // Also add cobblestone/dirt/logs gained while breaching walls!
                grantSimulatedBlockDrop(rec.inventory, state, blockId);
            }
        }
    }

    private static class_1799 chooseBestToolForBlock(HunterInventory inv, class_2680 state) {
        String id = McItems.blockId(state.method_26204());
        if (McItems.isLogBlock(state) || id.contains("planks") || id.contains("wood") || id.contains("fence")) {
            class_1799 axe = inv.findBestAxe();
            if (!axe.method_7960()) return axe;
        }
        if (id.contains("dirt") || id.contains("grass") || id.contains("sand") || id.contains("gravel")) {
            class_1799 shov = inv.findBestShovel();
            if (!shov.method_7960()) return shov;
        }
        class_1799 pick = inv.findBestPickaxe();
        return pick.method_7960() ? inv.findBestMeleeWeapon() : pick;
    }

    private static void grantSimulatedBlockDrop(HunterInventory inv, class_2680 state, String blockId) {
        if (McItems.isLogBlock(state)) {
            inv.addItem(McItems.stack("oak_log", 1));
        } else if (blockId.equals("stone") || blockId.equals("cobblestone") || blockId.equals("deepslate")) {
            inv.addItem(McItems.stack("cobblestone", 1));
        } else if (blockId.equals("iron_ore") || blockId.equals("deepslate_iron_ore")) {
            inv.addItem(McItems.stack("raw_iron", 1));
        } else if (blockId.equals("coal_ore") || blockId.equals("deepslate_coal_ore")) {
            inv.addItem(McItems.stack("coal", 1));
        } else if (blockId.equals("dirt") || blockId.equals("grass_block")) {
            inv.addItem(McItems.stack("dirt", 1));
        } else if (blockId.equals("ice") || blockId.equals("packed_ice")) {
            inv.addItem(McItems.stack("packed_ice", 1));
        } else {
            class_1792 asItem = McItems.item(blockId);
            if (asItem != null) {
                inv.addItem(new class_1799(asItem, 1));
            }
        }
    }

    private static boolean isPlayerThreatening(class_3222 player) {
        if (!player.method_6039()) return false;
        class_1799 active = player.method_6047();
        return McItems.isBow(active.method_7909()) || McItems.isSword(active.method_7909()) || McItems.isAxe(active.method_7909());
    }

    private static boolean isPlayerBlocking(class_3222 player) {
        if (!player.method_6039()) return false;
        return McItems.isShield(player.method_6047().method_7909()) || McItems.isShield(player.method_6079().method_7909());
    }
}
