package com.aihunt.hot;

import net.minecraft.class_1937;
import net.minecraft.class_2338;
import net.minecraft.class_5321;

import java.util.UUID;

public final class VirtualHunterRecord {
    public final int hunterId;
    public final int skinSeed;
    public final String displayName;

    public boolean alive = true;
    public class_5321<class_1937> dimension = class_1937.field_25179;
    public double x;
    public double y;
    public double z;
    public float hp = 20.0f;
    public float maxHp = 20.0f;

    public UUID activeEntityUuid = null;
    public final HunterInventory inventory = new HunterInventory();

    // Runtime AI blackboard per hunter
    public int virtualWorkTicks = 0;
    public long lastTickProcessed = 0;
    public class_2338 currentTaskPos = null;
    public String currentGoal = "CHASE";
    public HtnGoalPlanner.GoalType cachedGoal = HtnGoalPlanner.GoalType.HUNT_PLAYER;
    public long lastTableCheckTick = -100;
    public boolean cachedNearTable = false;
    public int breakTicks = 0;
    public int eatingTicks = 0;
    public int bowCooldown = 0;
    public int pearlCooldown = 0;
    public int blockCooldown = 0;
    public int mlgPickupTick = -1;
    public class_2338 mlgWaterPos = null;
    public int pillarCooldown = 0;
    public boolean gatheringScaffold = false;
    public class_2338 scaffoldDigPos = null;
    public int noResourceCooldown = 0;
    public int stuckTicks = 0;
    public double lastCheckX, lastCheckY, lastCheckZ;
    public long retaliateUntilTick = 0;
    public UUID retaliateTargetUuid = null;
    public UUID assignedTargetUuid = null;
    public long lastAssignedTick = 0;

    public VirtualHunterRecord(int hunterId, int skinSeed, class_5321<class_1937> dim, double x, double y, double z) {
        this.hunterId = hunterId;
        this.skinSeed = skinSeed;
        this.displayName = "AI-" + hunterId;
        this.dimension = dim;
        this.x = x;
        this.y = y;
        this.z = z;
        this.lastCheckX = x;
        this.lastCheckY = y;
        this.lastCheckZ = z;
        // Every hunter spawns with a starter Water Bucket for MLG drops
        this.inventory.addItem(McItems.stack("water_bucket", 1));
    }

    public boolean isMaterialized() {
        return activeEntityUuid != null;
    }

    public void tickVirtualProgression(SwarmBlackboard board, AiHuntConfig cfg, long tick) {
        if (!alive || cfg.freezeAi) return;
        virtualWorkTicks++;

        // Simulate realistic off-camera resource gathering & crafting cadence
        if (virtualWorkTicks == 60 && inventory.countLogs() < 4) {
            inventory.addItem(McItems.stack("oak_log", 4));
        } else if (virtualWorkTicks == 110 && inventory.getBestPickaxeTier() < 1) {
            HtnGoalPlanner.craftWoodenTier(inventory);
        } else if (virtualWorkTicks == 180 && inventory.count("cobblestone") < 12) {
            inventory.addItem(McItems.stack("cobblestone", 12));
        } else if (virtualWorkTicks == 220 && inventory.getBestPickaxeTier() < 2) {
            HtnGoalPlanner.craftStoneTier(inventory);
        } else if (virtualWorkTicks == 340 && cfg.aiSkillLevel >= 2 && inventory.count("iron_ingot") < 5) {
            inventory.addItem(McItems.stack("iron_ingot", 6));
            HtnGoalPlanner.craftIronTier(inventory);
        }

        // Advance horizontally along real distance toward assigned target sighting (zero teleporting)
        SwarmBlackboard.Sighting sight = board.getSighting(dimension, assignedTargetUuid, x, z);
        if (sight != null) {
            double dx = sight.x() - x;
            double dz = sight.z() - z;
            double dist = Math.hypot(dx, dz);
            if (dist > 4.0) {
                double maxStep = dist > 160.0 ? 3.2 : 2.1;
                double step = Math.min(dist - 2.0, maxStep);
                x += (dx / dist) * step;
                z += (dz / dist) * step;
            }
        }
    }

    public void tryVirtualPortalTransition(SwarmBlackboard board, net.minecraft.class_5321<class_1937> targetDim, long tick) {
        if (dimension.equals(targetDim)) return;
        SwarmBlackboard.PortalLink portal = board.getPortal(dimension, targetDim);
        if (portal != null) {
            double dx = portal.pos().method_10263() + 0.5 - x;
            double dz = portal.pos().method_10260() + 0.5 - z;
            double dist = Math.hypot(dx, dz);
            if (dist <= 3.5) {
                dimension = targetDim;
                if (portal.exitPos() != null) {
                    x = portal.exitPos().method_10263() + 0.5 + ((hunterId % 5) - 2) * 0.6;
                    y = portal.exitPos().method_10264();
                    z = portal.exitPos().method_10260() + 0.5 + (((hunterId / 5) % 5) - 2) * 0.6;
                } else {
                    SwarmBlackboard.Sighting destSight = board.getSighting(targetDim);
                    if (destSight != null) {
                        x = destSight.x();
                        y = destSight.y();
                        z = destSight.z();
                    }
                }
            } else {
                double step = Math.min(dist, 2.1);
                x += (dx / dist) * step;
                z += (dz / dist) * step;
            }
        }
    }
}
