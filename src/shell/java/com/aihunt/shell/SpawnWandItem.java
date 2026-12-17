package com.aihunt.shell;

import net.minecraft.class_1268;
import net.minecraft.class_1271;
import net.minecraft.class_1657;
import net.minecraft.class_1792;
import net.minecraft.class_1799;
import net.minecraft.class_1937;

public class SpawnWandItem extends class_1792 {
    public SpawnWandItem(class_1792.class_1793 settings) {
        super(settings);
    }

    @Override
    public class_1271<class_1799> method_7836(class_1937 world, class_1657 user, class_1268 hand) {
        AiHuntBridge.engine().onUseSpawnWand(world, user, hand);
        return class_1271.method_29237(user.method_5998(hand), world.method_8608());
    }
}
