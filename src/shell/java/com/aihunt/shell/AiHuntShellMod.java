package com.aihunt.shell;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.class_1299;
import net.minecraft.class_1308;
import net.minecraft.class_1311;
import net.minecraft.class_1792;
import net.minecraft.class_1799;
import net.minecraft.class_2170;
import net.minecraft.class_2378;
import net.minecraft.class_2960;
import net.minecraft.class_5134;
import net.minecraft.class_7923;

import java.util.List;

public class AiHuntShellMod implements ModInitializer {
    @Override
    public void onInitialize() {
        AiHuntBridge.HUNTER_TYPE = class_2378.method_10230(
                class_7923.field_41177,
                new class_2960(AiHuntBridge.MOD_ID, "hunter"),
                class_1299.class_1300.method_5903(HunterEntity::new, class_1311.field_6302)
                        .method_17687(0.6f, 1.8f)
                        .method_27299(80)
                        .method_27300(2)
                        .method_5905("hunter")
        );

        FabricDefaultAttributeRegistry.register(
                AiHuntBridge.HUNTER_TYPE,
                class_1308.method_26828()
                        .method_26868(class_5134.field_23716, 20.0)
                        .method_26868(class_5134.field_23719, 0.34)
                        .method_26868(class_5134.field_23721, 2.0)
                        .method_26868(class_5134.field_23717, 64.0)
        );

        AiHuntBridge.SPAWN_WAND = class_2378.method_10230(
                class_7923.field_41178,
                new class_2960(AiHuntBridge.MOD_ID, "spawn_wand"),
                new SpawnWandItem(new class_1792.class_1793().method_7889(1))
        );

        AiHuntBridge.HUNTER_COMPASS = class_2378.method_10230(
                class_7923.field_41178,
                new class_2960(AiHuntBridge.MOD_ID, "hunter_compass"),
                new class_1792(new class_1792.class_1793().method_7889(1))
        );

        AiHuntHubCompat.registerMain(() -> List.of(
                new class_1799(AiHuntBridge.SPAWN_WAND),
                new class_1799(AiHuntBridge.HUNTER_COMPASS)
        ));

        AiHuntAgent.loadFromPathOrDefault(null);

        ServerLifecycleEvents.SERVER_STARTING.register(server -> {
            AiHuntBridge.SERVER = server;
            AiHuntBridge.engine().onServerStarting(server);
        });
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            AiHuntBridge.SERVER = server;
            AiHuntBridge.engine().onServerStarted(server);
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            AiHuntBridge.engine().onServerStopping(server);
            AiHuntBridge.SERVER = null;
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (!AiHuntHubCompat.isEnabled(AiHuntBridge.MOD_ID)) return;
            AiHuntBridge.engine().onServerTick(server);
        });

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
                AiHuntBridge.engine().onPlayerJoin(server, handler.field_14140));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                AiHuntBridge.engine().onPlayerDisconnect(server, handler.field_14140));

        ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
            if (!AiHuntHubCompat.isEnabled(AiHuntBridge.MOD_ID)) return true;
            return AiHuntBridge.engine().onAllowLivingDeath(entity, source, amount);
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (!AiHuntHubCompat.isEnabled(AiHuntBridge.MOD_ID)) return;
            AiHuntBridge.engine().onAfterLivingDeath(entity, source);
        });

        ServerPlayNetworking.registerGlobalReceiver(AiHuntBridge.PACKET_C2S, (server, player, handler, buf, responseSender) ->
                AiHuntBridge.engine().onReceiveC2S(server, player, buf));

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            dispatcher.register(
                    class_2170.method_9247("ai")
                            .executes(ctx -> AiHuntBridge.engine().executeCommand(ctx, "menu"))
                            .then(class_2170.method_9244("args", StringArgumentType.greedyString())
                                    .executes(ctx -> AiHuntBridge.engine().executeCommand(ctx, StringArgumentType.getString(ctx, "args"))))
            );
        });
    }
}
