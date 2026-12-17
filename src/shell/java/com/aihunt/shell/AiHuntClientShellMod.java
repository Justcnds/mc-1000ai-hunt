package com.aihunt.shell;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.object.builder.v1.client.model.FabricModelPredicateProviderRegistry;
import net.minecraft.class_2960;
import net.minecraft.class_304;
import net.minecraft.class_310;
import net.minecraft.class_3675;
import net.minecraft.class_7391;
import org.lwjgl.glfw.GLFW;

public class AiHuntClientShellMod implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        EntityRendererRegistry.register(AiHuntBridge.HUNTER_TYPE, HunterEntityRenderer::new);

        FabricModelPredicateProviderRegistry.register(
                AiHuntBridge.HUNTER_COMPASS,
                new class_2960("angle"),
                new class_7391((world, stack, entity) -> AiHuntBridge.engine().getCompassTarget(world, stack, entity))
        );
        FabricModelPredicateProviderRegistry.register(
                AiHuntBridge.HUNTER_COMPASS,
                new class_2960(AiHuntBridge.MOD_ID, "active"),
                (stack, world, entity, seed) -> AiHuntBridge.engine().isCompassActive() ? 1.0f : 0.0f
        );

        AiHuntBridge.KEY_MENU = KeyBindingHelper.registerKeyBinding(new class_304(
                "key.mc_1000ai_hunt.menu",
                class_3675.class_307.field_1668,
                GLFW.GLFW_KEY_M,
                "key.categories.mc_1000ai_hunt"
        ));
        AiHuntBridge.KEY_REVIVE = KeyBindingHelper.registerKeyBinding(new class_304(
                "key.mc_1000ai_hunt.revive",
                class_3675.class_307.field_1668,
                GLFW.GLFW_KEY_F7,
                "key.categories.mc_1000ai_hunt"
        ));
        AiHuntBridge.KEY_TOGGLE_FREEZE = KeyBindingHelper.registerKeyBinding(new class_304(
                "key.mc_1000ai_hunt.toggle_freeze",
                class_3675.class_307.field_1668,
                GLFW.GLFW_KEY_K,
                "key.categories.mc_1000ai_hunt"
        ));

        AiHuntHubCompat.registerClient();

        AiHuntBridge.engine().onClientInit();

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (!AiHuntHubCompat.isEnabled(AiHuntBridge.MOD_ID)) return;
            AiHuntBridge.engine().onClientTick(client);
        });
        HudRenderCallback.EVENT.register((context, tickDelta) -> {
            if (!AiHuntHubCompat.isEnabled(AiHuntBridge.MOD_ID)) return;
            AiHuntBridge.engine().onHudRender(context, tickDelta);
        });

        ClientPlayNetworking.registerGlobalReceiver(AiHuntBridge.PACKET_S2C, (client, handler, buf, responseSender) ->
                AiHuntBridge.engine().onReceiveS2C(client, buf));
    }
}
