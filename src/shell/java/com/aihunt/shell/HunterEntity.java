package com.aihunt.shell;

import net.minecraft.class_1282;
import net.minecraft.class_1297;
import net.minecraft.class_1299;
import net.minecraft.class_1314;
import net.minecraft.class_1937;
import net.minecraft.class_2487;
import net.minecraft.class_2940;
import net.minecraft.class_2943;
import net.minecraft.class_2945;

public class HunterEntity extends class_1314 {
    public static final class_2940<Integer> DATA_HUNTER_ID =
            class_2945.method_12791(HunterEntity.class, class_2943.field_13327);
    public static final class_2940<Integer> DATA_SKIN_SEED =
            class_2945.method_12791(HunterEntity.class, class_2943.field_13327);
    public static final class_2940<String> DATA_HUNTER_LABEL =
            class_2945.method_12791(HunterEntity.class, class_2943.field_13326);
    public static final class_2940<Integer> DATA_ACTION_FLAGS =
            class_2945.method_12791(HunterEntity.class, class_2943.field_13327);

    public static final int FLAG_BLOCKING = 1;
    public static final int FLAG_BOW_AIM = 2;
    public static final int FLAG_MINING = 4;
    public static final int FLAG_EATING = 8;
    public static final int FLAG_SPRINTING = 16;

    public HunterEntity(class_1299<? extends class_1314> entityType, class_1937 world) {
        super(entityType, world);
    }

    @Override
    protected void method_5693() {
        super.method_5693();
        this.field_6011.method_12784(DATA_HUNTER_ID, -1);
        this.field_6011.method_12784(DATA_SKIN_SEED, 0);
        this.field_6011.method_12784(DATA_HUNTER_LABEL, "");
        this.field_6011.method_12784(DATA_ACTION_FLAGS, 0);
    }

    public int getHunterId() {
        return this.field_6011.method_12789(DATA_HUNTER_ID);
    }

    public void setHunterId(int id) {
        this.field_6011.method_12778(DATA_HUNTER_ID, id);
    }

    public int getSkinSeed() {
        return this.field_6011.method_12789(DATA_SKIN_SEED);
    }

    public void setSkinSeed(int seed) {
        this.field_6011.method_12778(DATA_SKIN_SEED, seed);
    }

    public String getHunterLabel() {
        return this.field_6011.method_12789(DATA_HUNTER_LABEL);
    }

    public void setHunterLabel(String label) {
        this.field_6011.method_12778(DATA_HUNTER_LABEL, label == null ? "" : label);
    }

    public int getActionFlags() {
        return this.field_6011.method_12789(DATA_ACTION_FLAGS);
    }

    public void setActionFlags(int flags) {
        this.field_6011.method_12778(DATA_ACTION_FLAGS, flags);
    }

    @Override
    protected void method_5958() {
        AiHuntBridge.engine().tickHunter(this);
    }

    @Override
    protected void method_6070() {
        // Throttle O(N^2) entity cramming/push queries to every 4 ticks with identical gameplay & visuals
        if ((this.field_6012 + this.method_5628()) % 4 == 0) {
            super.method_6070();
        }
    }

    @Override
    public boolean method_5974(double distanceSquared) {
        return false;
    }

    @Override
    public boolean method_5643(class_1282 source, float amount) {
        if (!AiHuntBridge.engine().allowHunterDamage(this, source, amount)) {
            return false;
        }
        return super.method_5643(source, amount);
    }

    @Override
    public void method_6078(class_1282 damageSource) {
        super.method_6078(damageSource);
        AiHuntBridge.engine().onHunterDeath(this, damageSource);
    }

    @Override
    public void method_5749(class_2487 nbt) {
        super.method_5749(nbt);
        nbt.method_10569("AiHunterId", getHunterId());
        nbt.method_10569("AiSkinSeed", getSkinSeed());
        nbt.method_10582("AiHunterLabel", getHunterLabel());
        AiHuntBridge.engine().writeHunterNbt(this, nbt);
    }

    @Override
    public void method_5652(class_2487 nbt) {
        super.method_5652(nbt);
        if (nbt.method_10545("AiHunterId")) {
            setHunterId(nbt.method_10550("AiHunterId"));
        }
        if (nbt.method_10545("AiSkinSeed")) {
            setSkinSeed(nbt.method_10550("AiSkinSeed"));
        }
        if (nbt.method_10545("AiHunterLabel")) {
            setHunterLabel(nbt.method_10558("AiHunterLabel"));
        }
        AiHuntBridge.engine().readHunterNbt(this, nbt);
    }
}
