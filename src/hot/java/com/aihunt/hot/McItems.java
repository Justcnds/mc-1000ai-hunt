package com.aihunt.hot;

import net.minecraft.class_1738;
import net.minecraft.class_1743;
import net.minecraft.class_1747;
import net.minecraft.class_1753;
import net.minecraft.class_1792;
import net.minecraft.class_1799;
import net.minecraft.class_1810;
import net.minecraft.class_1819;
import net.minecraft.class_1821;
import net.minecraft.class_1829;
import net.minecraft.class_1831;
import net.minecraft.class_2248;
import net.minecraft.class_2680;
import net.minecraft.class_2960;
import net.minecraft.class_3481;
import net.minecraft.class_4174;
import net.minecraft.class_7923;

import java.util.HashMap;
import java.util.Map;

public final class McItems {
    private static final Map<String, class_1792> ITEM_CACHE = new HashMap<>();
    private static final Map<String, class_2248> BLOCK_CACHE = new HashMap<>();

    public static final class_2248 CRAFTING_TABLE = block("crafting_table");
    public static final class_2248 STONE = block("stone");
    public static final class_2248 COBBLESTONE = block("cobblestone");
    public static final class_2248 DEEPSLATE = block("deepslate");
    public static final class_2248 IRON_ORE = block("iron_ore");
    public static final class_2248 DEEPSLATE_IRON_ORE = block("deepslate_iron_ore");
    public static final class_2248 NETHER_PORTAL = block("nether_portal");
    public static final class_2248 END_PORTAL = block("end_portal");
    public static final class_2248 WATER = block("water");
    public static final class_2248 AIR = block("air");

    public static boolean isStoneBlock(class_2248 b) {
        return b == STONE || b == COBBLESTONE || b == DEEPSLATE;
    }

    public static boolean isIronOreBlock(class_2248 b) {
        return b == IRON_ORE || b == DEEPSLATE_IRON_ORE;
    }

    public static boolean isPortalBlock(class_2248 b) {
        return b == NETHER_PORTAL || b == END_PORTAL;
    }

    public static class_1792 item(String id) {
        return ITEM_CACHE.computeIfAbsent(id, k ->
                class_7923.field_41178.method_10223(new class_2960("minecraft", k)));
    }

    public static class_2248 block(String id) {
        return BLOCK_CACHE.computeIfAbsent(id, k ->
                class_7923.field_41175.method_10223(new class_2960("minecraft", k)));
    }

    public static class_1799 stack(String id, int count) {
        class_1792 it = item(id);
        if (it == null) return class_1799.field_8037;
        return new class_1799(it, count);
    }

    public static String itemId(class_1792 item) {
        class_2960 rl = class_7923.field_41178.method_10221(item);
        return rl == null ? "air" : rl.method_12832();
    }

    public static String blockId(class_2248 block) {
        class_2960 rl = class_7923.field_41175.method_10221(block);
        return rl == null ? "air" : rl.method_12832();
    }

    public static boolean isLogBlock(class_2680 state) {
        if (state.method_26164(class_3481.field_15475)) return true;
        String id = blockId(state.method_26204());
        return id.endsWith("_log") || id.endsWith("_stem") || id.endsWith("_wood");
    }

    public static boolean isLogItem(class_1792 it) {
        String id = itemId(it);
        return id.endsWith("_log") || id.endsWith("_stem");
    }

    public static boolean isPlankItem(class_1792 it) {
        return itemId(it).endsWith("_planks");
    }

    public static boolean isPickaxe(class_1792 it) {
        return it instanceof class_1810;
    }

    public static boolean isAxe(class_1792 it) {
        return it instanceof class_1743;
    }

    public static boolean isShovel(class_1792 it) {
        return it instanceof class_1821;
    }

    public static boolean isSword(class_1792 it) {
        return it instanceof class_1829;
    }

    public static boolean isShield(class_1792 it) {
        return it instanceof class_1819;
    }

    public static boolean isBow(class_1792 it) {
        return it instanceof class_1753;
    }

    public static boolean isFood(class_1792 it) {
        class_4174 food = it.method_19264();
        return food != null && food.method_19230() > 0;
    }

    public static int foodNutrition(class_1792 it) {
        class_4174 food = it.method_19264();
        return food == null ? 0 : food.method_19230();
    }

    public static boolean isPlaceableBuildingBlock(class_1792 it) {
        if (!(it instanceof class_1747)) return false;
        String id = itemId(it);
        if (id.equals("snow") || id.contains("crafting_table") || id.contains("furnace") || id.contains("chest")
                || id.contains("barrel") || id.contains("tnt") || id.contains("leaves")
                || id.contains("sapling") || id.contains("torch") || id.contains("slab")
                || id.contains("stairs") || id.contains("fence") || id.contains("wall")
                || id.contains("door") || id.contains("button") || id.contains("plate")
                || id.contains("carpet") || id.contains("bed") || id.contains("pane")
                || id.contains("bars") || id.contains("rail") || id.contains("sign")
                || id.contains("banner") || id.contains("flower") || id.contains("grass")
                || id.contains("fern") || id.contains("vine") || id.contains("mushroom")
                || id.contains("sand") || id.contains("gravel")) {
            return false;
        }
        return true;
    }

    public static int toolTier(class_1792 it) {
        if (it instanceof class_1831 tool) {
            return tool.method_8022().method_8025() + 1; // 1=wood/gold, 2=stone, 3=iron, 4=diamond
        }
        return 0;
    }

    public static float weaponScore(class_1792 it) {
        if (it instanceof class_1829 sword) {
            return 4.0f + sword.method_8020();
        }
        if (it instanceof class_1743 axe) {
            return 3.5f + axe.method_8022().method_8028();
        }
        if (it instanceof class_1810 pick) {
            return 1.5f + pick.method_8022().method_8028();
        }
        return 0.0f;
    }

    public static boolean isArmor(class_1792 it) {
        return it instanceof class_1738;
    }
}
