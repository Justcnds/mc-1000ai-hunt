package com.aihunt.hot;

import com.aihunt.shell.HunterEntity;
import net.minecraft.class_1297;
import net.minecraft.class_1937;
import net.minecraft.class_2338;
import net.minecraft.class_2680;
import net.minecraft.class_3218;
import net.minecraft.class_3222;
import net.minecraft.class_5321;
import net.minecraft.server.MinecraftServer;

import java.util.UUID;

public final class DimensionChaser {
    public static int findSafeStandY(class_3218 world, int x, int z, int hintY) {
        int minY = world.method_31607();
        int maxY = Math.min(minY + world.method_31605() - 3, 250);
        boolean isNether = world.method_27983().equals(class_1937.field_25180);
        if (isNether && hintY < 118) {
            maxY = Math.min(maxY, 118);
        }

        // Fast O(1) surface heightmap lookup on Overworld / End
        if (!isNether) {
            int topY = world.method_8624(net.minecraft.class_2902.class_2903.field_13203, x, z);
            if (topY > minY + 1 && isStandable(world, x, topY, z)) {
                return topY;
            }
            for (int dy = 1; dy <= 8; dy++) {
                if (topY + dy < maxY && isStandable(world, x, topY + dy, z)) return topY + dy;
                if (topY - dy > minY + 1 && isStandable(world, x, topY - dy, z)) return topY - dy;
            }
        }

        int start = Math.max(minY + 1, Math.min(maxY, hintY + 6));
        for (int delta = 0; delta <= 24; delta++) {
            int yDown = start - delta;
            if (yDown > minY + 1 && isStandable(world, x, yDown, z)) return yDown;
            int yUp = hintY + delta;
            if (yUp < maxY && isStandable(world, x, yUp, z)) return yUp;
        }
        return Math.max(minY + 4, hintY);
    }

    public static boolean isStandable(class_3218 world, int x, int y, int z) {
        class_2338 feet = new class_2338(x, y, z);
        class_2338 below = feet.method_10074();
        class_2338 head = feet.method_10084();
        class_2680 sBelow = world.method_8320(below);
        class_2680 sFeet = world.method_8320(feet);
        class_2680 sHead = world.method_8320(head);
        if (sBelow.method_26215() || !sBelow.method_26227().method_15769()) return false;
        if (sBelow.method_26220(world, below).method_1110()) return false;
        if (!sFeet.method_26215() || !sFeet.method_26227().method_15769()) return false;
        if (!sHead.method_26215() || !sHead.method_26227().method_15769()) return false;
        return true;
    }

    private static class_2338 findExitStandPos(class_3218 world, class_2338 anchor, int spreadSeed) {
        int minY = world.method_31607();
        int maxY = Math.min(minY + world.method_31605() - 3,
                world.method_27983().equals(class_1937.field_25180) ? 118 : 250);
        int baseX = anchor.method_10263();
        int baseY = anchor.method_10264();
        int baseZ = anchor.method_10260();

        int[][] offsets = {
                {2, 0}, {-2, 0}, {0, 2}, {0, -2},
                {2, 2}, {-2, 2}, {2, -2}, {-2, -2},
                {1, 0}, {-1, 0}, {0, 1}, {0, -1},
                {3, 0}, {-3, 0}, {0, 3}, {0, -3},
                {0, 0}
        };
        int startIdx = Math.floorMod(spreadSeed, offsets.length - 1);
        for (int i = 0; i < offsets.length; i++) {
            int idx = (i == offsets.length - 1) ? offsets.length - 1 : (startIdx + i) % (offsets.length - 1);
            int cx = baseX + offsets[idx][0];
            int cz = baseZ + offsets[idx][1];
            for (int dy = 0; dy <= 4; dy++) {
                for (int sign : dy == 0 ? new int[]{0} : new int[]{1, -1}) {
                    int cy = baseY + dy * sign;
                    if (cy <= minY + 1 || cy >= maxY) continue;
                    if (isStandable(world, cx, cy, cz)) {
                        return new class_2338(cx, cy, cz);
                    }
                }
            }
        }
        int safeY = findSafeStandY(world, baseX, baseZ, baseY);
        return new class_2338(baseX, safeY, baseZ);
    }

    public static class_2338 findNearbyPortal(class_3218 world, class_2338 center, int radius) {
        class_2338.class_2339 mutable = new class_2338.class_2339();
        int rY = Math.min(radius, 8);
        for (int dx = -radius; dx <= radius; dx += 2) {
            for (int dz = -radius; dz <= radius; dz += 2) {
                for (int dy = -rY; dy <= rY; dy++) {
                    mutable.method_10103(center.method_10263() + dx, center.method_10264() + dy, center.method_10260() + dz);
                    if (McItems.isPortalBlock(world.method_8320(mutable).method_26204())) {
                        return mutable.method_10062();
                    }
                }
            }
        }
        return null;
    }

    private static class_2338 resolveDestinationAnchor(class_3218 srcWorld, class_3218 destWorld,
                                                       class_2338 hunterPos, SwarmBlackboard.PortalLink recorded,
                                                       SwarmBlackboard board) {
        if (recorded != null && recorded.exitPos() != null) {
            return recorded.exitPos();
        }
        class_5321<class_1937> srcDim = srcWorld.method_27983();
        class_5321<class_1937> dstDim = destWorld.method_27983();
        if (dstDim.equals(class_1937.field_25181)) {
            return new class_2338(100, 49, 0);
        }
        if (srcDim.equals(class_1937.field_25179) && dstDim.equals(class_1937.field_25180)) {
            class_2338 guess = new class_2338(Math.floorDiv(hunterPos.method_10263(), 8), Math.min(90, hunterPos.method_10264()), Math.floorDiv(hunterPos.method_10260(), 8));
            class_2338 found = findNearbyPortal(destWorld, guess, 32);
            return found != null ? found : guess;
        }
        if (srcDim.equals(class_1937.field_25180) && dstDim.equals(class_1937.field_25179)) {
            class_2338 guess = new class_2338(hunterPos.method_10263() * 8, hunterPos.method_10264(), hunterPos.method_10260() * 8);
            class_2338 found = findNearbyPortal(destWorld, guess, 32);
            return found != null ? found : guess;
        }
        SwarmBlackboard.Sighting sight = board.getSighting(dstDim);
        if (sight != null) {
            return new class_2338((int) Math.floor(sight.x()), (int) Math.floor(sight.y()), (int) Math.floor(sight.z()));
        }
        return new class_2338(0, 72, 0);
    }

    public static void tryChaseThroughDimension(MinecraftServer server, VirtualHunterPool pool, HunterEntity hunter,
                                                VirtualHunterRecord rec, SwarmBlackboard board,
                                                class_3222 targetPlayer, long tick) {
        class_5321<class_1937> hunterDim = hunter.method_37908().method_27983();
        class_5321<class_1937> playerDim = targetPlayer.method_37908().method_27983();
        if (hunterDim.equals(playerDim)) return;

        // Check if standing inside or right next to a portal matching targetDim
        if (hunter.method_37908() instanceof class_3218 sw) {
            class_2338 hp = hunter.method_24515();
            String bid = McItems.blockId(sw.method_8320(hp).method_26204());
            boolean atPortal = bid.equals("nether_portal") || bid.equals("end_portal");
            if (!atPortal) {
                atPortal = findNearbyPortal(sw, hp, 2) != null;
            }
            SwarmBlackboard.PortalLink recorded = board.getPortal(hunterDim, playerDim);
            if (!atPortal && recorded != null && hp.method_10262(recorded.pos()) < 12.25) {
                atPortal = true;
            }
            if (atPortal) {
                class_3218 destWorld = server.method_3847(playerDim);
                if (destWorld != null) {
                    class_2338 anchor = resolveDestinationAnchor(sw, destWorld, hp, recorded, board);
                    class_2338 exitStand = findExitStandPos(destWorld, anchor, rec.hunterId);
                    UUID oldUuid = hunter.method_5667();
                    class_1297 moved = hunter.method_5731(destWorld);
                    if (moved instanceof HunterEntity newEnt) {
                        newEnt.method_5808(
                                exitStand.method_10263() + 0.5,
                                exitStand.method_10264(),
                                exitStand.method_10260() + 0.5,
                                newEnt.method_36454(),
                                newEnt.method_36455()
                        );
                        newEnt.field_6017 = 0.0f;
                        rec.dimension = playerDim;
                        rec.x = exitStand.method_10263() + 0.5;
                        rec.y = exitStand.method_10264();
                        rec.z = exitStand.method_10260() + 0.5;
                        pool.onEntityChangedDimension(oldUuid, newEnt, rec);
                    }
                }
            }
        }
    }
}
