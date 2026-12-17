package com.aihunt.hot;

import com.aihunt.shell.HunterEntity;
import net.minecraft.class_1304;
import net.minecraft.class_1738;
import net.minecraft.class_1792;
import net.minecraft.class_1799;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

public final class HunterInventory {
    public static final int SIZE = 36;
    public final class_1799[] slots = new class_1799[SIZE];
    public class_1799 head = class_1799.field_8037;
    public class_1799 chest = class_1799.field_8037;
    public class_1799 legs = class_1799.field_8037;
    public class_1799 feet = class_1799.field_8037;
    public class_1799 offhand = class_1799.field_8037;

    public HunterInventory() {
        for (int i = 0; i < SIZE; i++) {
            slots[i] = class_1799.field_8037;
        }
    }

    public boolean addItem(class_1799 incoming) {
        if (incoming == null || incoming.method_7960()) return false;
        class_1799 copy = incoming.method_7972();

        // Try auto-equip better armor immediately
        if (copy.method_7909() instanceof class_1738 armor) {
            class_1304 slot = armor.method_7685();
            if (tryEquipArmor(slot, copy)) return true;
        }

        // Merge with existing stacks
        int maxStack = copy.method_7936();
        for (int i = 0; i < SIZE; i++) {
            class_1799 cur = slots[i];
            if (!cur.method_7960() && class_1799.method_31577(cur, copy) && cur.method_7947() < maxStack) {
                int space = maxStack - cur.method_7947();
                int move = Math.min(space, copy.method_7947());
                cur.method_7939(cur.method_7947() + move);
                copy.method_7934(move);
                if (copy.method_7960()) return true;
            }
        }
        // Place in empty slot
        for (int i = 0; i < SIZE; i++) {
            if (slots[i].method_7960()) {
                slots[i] = copy;
                return true;
            }
        }
        return false;
    }

    private boolean tryEquipArmor(class_1304 slot, class_1799 item) {
        int newDef = ((class_1738) item.method_7909()).method_7687();
        class_1799 current = switch (slot) {
            case field_6169 -> head;
            case field_6174 -> chest;
            case field_6172 -> legs;
            case field_6166 -> feet;
            default -> class_1799.field_8037;
        };
        int curDef = (current.method_7909() instanceof class_1738 a) ? a.method_7687() : 0;
        if (newDef > curDef) {
            switch (slot) {
                case field_6169 -> head = item;
                case field_6174 -> chest = item;
                case field_6172 -> legs = item;
                case field_6166 -> feet = item;
                default -> {}
            }
            if (!current.method_7960()) {
                addItem(current);
            }
            return true;
        }
        return false;
    }

    public int count(String itemId) {
        return count(it -> McItems.itemId(it).equals(itemId));
    }

    public int count(Predicate<class_1792> pred) {
        int sum = 0;
        for (class_1799 s : slots) {
            if (!s.method_7960() && pred.test(s.method_7909())) {
                sum += s.method_7947();
            }
        }
        if (!offhand.method_7960() && pred.test(offhand.method_7909())) {
            sum += offhand.method_7947();
        }
        return sum;
    }

    public boolean consume(String itemId, int amount) {
        return consume(it -> McItems.itemId(it).equals(itemId), amount);
    }

    public boolean consume(Predicate<class_1792> pred, int amount) {
        if (count(pred) < amount) return false;
        int need = amount;
        for (int i = 0; i < SIZE && need > 0; i++) {
            class_1799 s = slots[i];
            if (!s.method_7960() && pred.test(s.method_7909())) {
                int take = Math.min(need, s.method_7947());
                s.method_7934(take);
                if (s.method_7947() <= 0) slots[i] = class_1799.field_8037;
                need -= take;
            }
        }
        if (need > 0 && !offhand.method_7960() && pred.test(offhand.method_7909())) {
            int take = Math.min(need, offhand.method_7947());
            offhand.method_7934(take);
            if (offhand.method_7947() <= 0) offhand = class_1799.field_8037;
        }
        return true;
    }

    public boolean replaceFirst(String oldId, class_1799 replacement) {
        if (!offhand.method_7960() && McItems.itemId(offhand.method_7909()).equals(oldId)) {
            offhand = replacement;
            return true;
        }
        for (int i = 0; i < SIZE; i++) {
            if (!slots[i].method_7960() && McItems.itemId(slots[i].method_7909()).equals(oldId)) {
                slots[i] = replacement;
                return true;
            }
        }
        return false;
    }

    public int countLogs() {
        return count(McItems::isLogItem);
    }

    public int countPlanks() {
        return count(McItems::isPlankItem);
    }

    public int getBestPickaxeTier() {
        int best = 0;
        for (class_1799 s : slots) {
            if (!s.method_7960() && McItems.isPickaxe(s.method_7909())) {
                best = Math.max(best, McItems.toolTier(s.method_7909()));
            }
        }
        return best;
    }

    public class_1799 findBestPickaxe() {
        class_1799 best = class_1799.field_8037;
        int bestTier = 0;
        for (class_1799 s : slots) {
            if (!s.method_7960() && McItems.isPickaxe(s.method_7909())) {
                int t = McItems.toolTier(s.method_7909());
                if (t > bestTier) {
                    bestTier = t;
                    best = s;
                }
            }
        }
        return best;
    }

    public class_1799 findBestAxe() {
        class_1799 best = class_1799.field_8037;
        int bestTier = 0;
        for (class_1799 s : slots) {
            if (!s.method_7960() && McItems.isAxe(s.method_7909())) {
                int t = McItems.toolTier(s.method_7909());
                if (t > bestTier) {
                    bestTier = t;
                    best = s;
                }
            }
        }
        return best;
    }

    public class_1799 findBestShovel() {
        class_1799 best = class_1799.field_8037;
        int bestTier = 0;
        for (class_1799 s : slots) {
            if (!s.method_7960() && McItems.isShovel(s.method_7909())) {
                int t = McItems.toolTier(s.method_7909());
                if (t > bestTier) {
                    bestTier = t;
                    best = s;
                }
            }
        }
        return best;
    }

    public class_1799 findBestMeleeWeapon() {
        class_1799 best = class_1799.field_8037;
        float bestScore = 0;
        for (class_1799 s : slots) {
            if (!s.method_7960()) {
                float sc = McItems.weaponScore(s.method_7909());
                if (sc > bestScore) {
                    bestScore = sc;
                    best = s;
                }
            }
        }
        return best;
    }

    public class_1799 findBow() {
        for (class_1799 s : slots) {
            if (!s.method_7960() && McItems.isBow(s.method_7909())) return s;
        }
        return class_1799.field_8037;
    }

    public class_1799 findFood() {
        class_1799 best = class_1799.field_8037;
        int bestNut = 0;
        for (class_1799 s : slots) {
            if (!s.method_7960() && McItems.isFood(s.method_7909())) {
                int n = McItems.foodNutrition(s.method_7909());
                if (n > bestNut) {
                    bestNut = n;
                    best = s;
                }
            }
        }
        return best;
    }

    public boolean hasWaterBucket() {
        return count("water_bucket") > 0;
    }

    public boolean hasEmptyBucket() {
        return count("bucket") > 0;
    }

    public boolean hasShield() {
        if (!offhand.method_7960() && McItems.isShield(offhand.method_7909())) return true;
        return count(McItems::isShield) > 0;
    }

    public int countBuildingBlocks() {
        return count(McItems::isPlaceableBuildingBlock);
    }

    public class_1792 consumeOneBuildingBlock() {
        for (int i = 0; i < SIZE; i++) {
            class_1799 s = slots[i];
            if (!s.method_7960() && McItems.isPlaceableBuildingBlock(s.method_7909())) {
                class_1792 item = s.method_7909();
                s.method_7934(1);
                if (s.method_7947() <= 0) slots[i] = class_1799.field_8037;
                return item;
            }
        }
        return null;
    }

    private class_1792 lastSyncedMain = null;
    private class_1792 lastSyncedOff = null;
    private class_1792 lastSyncedHead = null;
    private class_1792 lastSyncedChest = null;
    private class_1792 lastSyncedLegs = null;
    private class_1792 lastSyncedFeet = null;

    public void syncEquipmentToEntity(HunterEntity entity, class_1799 mainOverride) {
        // Ensure shield stays in offhand if owned, else water_bucket for MLG visual
        if (!offhand.method_7960() && !McItems.isShield(offhand.method_7909()) && hasShield()) {
            addItem(offhand);
            offhand = class_1799.field_8037;
        }
        if (offhand.method_7960()) {
            if (consume(McItems::isShield, 1)) {
                offhand = McItems.stack("shield", 1);
            } else if (hasWaterBucket() && consume("water_bucket", 1)) {
                offhand = McItems.stack("water_bucket", 1);
            }
        }

        class_1799 main = (mainOverride != null && !mainOverride.method_7960()) ? mainOverride : findBestMeleeWeapon();
        if (main.method_7909() != lastSyncedMain) {
            lastSyncedMain = main.method_7909();
            entity.method_5673(class_1304.field_6173, main.method_7972());
        }
        if (offhand.method_7909() != lastSyncedOff) {
            lastSyncedOff = offhand.method_7909();
            entity.method_5673(class_1304.field_6171, offhand.method_7972());
        }
        if (head.method_7909() != lastSyncedHead) {
            lastSyncedHead = head.method_7909();
            entity.method_5673(class_1304.field_6169, head.method_7972());
        }
        if (chest.method_7909() != lastSyncedChest) {
            lastSyncedChest = chest.method_7909();
            entity.method_5673(class_1304.field_6174, chest.method_7972());
        }
        if (legs.method_7909() != lastSyncedLegs) {
            lastSyncedLegs = legs.method_7909();
            entity.method_5673(class_1304.field_6172, legs.method_7972());
        }
        if (feet.method_7909() != lastSyncedFeet) {
            lastSyncedFeet = feet.method_7909();
            entity.method_5673(class_1304.field_6166, feet.method_7972());
        }
    }

    public void forceResyncEquipment() {
        lastSyncedMain = null;
        lastSyncedOff = null;
        lastSyncedHead = null;
        lastSyncedChest = null;
        lastSyncedLegs = null;
        lastSyncedFeet = null;
    }

    public List<class_1799> dropAllItems() {
        List<class_1799> drops = new ArrayList<>();
        for (int i = 0; i < SIZE; i++) {
            if (!slots[i].method_7960()) {
                drops.add(slots[i].method_7972());
                slots[i] = class_1799.field_8037;
            }
        }
        if (!offhand.method_7960()) { drops.add(offhand.method_7972()); offhand = class_1799.field_8037; }
        if (!head.method_7960()) { drops.add(head.method_7972()); head = class_1799.field_8037; }
        if (!chest.method_7960()) { drops.add(chest.method_7972()); chest = class_1799.field_8037; }
        if (!legs.method_7960()) { drops.add(legs.method_7972()); legs = class_1799.field_8037; }
        if (!feet.method_7960()) { drops.add(feet.method_7972()); feet = class_1799.field_8037; }
        return drops;
    }

    public class_1799 takeShareableSpare() {
        // Share surplus pickaxe, sword, food, or blocks
        int pickaxes = count(McItems::isPickaxe);
        if (pickaxes > 1) {
            for (int i = 0; i < SIZE; i++) {
                if (!slots[i].method_7960() && McItems.isPickaxe(slots[i].method_7909())) {
                    class_1799 out = slots[i].method_7972();
                    out.method_7939(1);
                    slots[i].method_7934(1);
                    if (slots[i].method_7947() <= 0) slots[i] = class_1799.field_8037;
                    return out;
                }
            }
        }
        int blocks = countBuildingBlocks();
        if (blocks > 24) {
            int give = Math.min(8, blocks - 16);
            for (int i = 0; i < SIZE; i++) {
                if (!slots[i].method_7960() && McItems.isPlaceableBuildingBlock(slots[i].method_7909())) {
                    int take = Math.min(give, slots[i].method_7947());
                    class_1799 out = new class_1799(slots[i].method_7909(), take);
                    slots[i].method_7934(take);
                    if (slots[i].method_7947() <= 0) slots[i] = class_1799.field_8037;
                    return out;
                }
            }
        }
        return class_1799.field_8037;
    }
}
