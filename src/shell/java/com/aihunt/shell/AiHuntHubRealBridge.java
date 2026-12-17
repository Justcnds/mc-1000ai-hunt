package com.aihunt.shell;

import com.cnhub.api.CnHubApi;
import net.minecraft.class_1799;
import net.minecraft.class_310;
import net.minecraft.server.MinecraftServer;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.function.Supplier;

final class AiHuntHubRealBridge {
    private AiHuntHubRealBridge() {}

    static boolean isEnabled(String modId) { return CnHubApi.isEnabled(modId); }

    static void setEnabled(String modId, boolean enabled, MinecraftServer server, boolean broadcast) {
        CnHubApi.setEnabled(modId, enabled, server, broadcast);
    }

    static void registerMain(Supplier<List<class_1799>> items) {
        CnHubApi.registerCreativeItems(AiHuntBridge.MOD_ID, "1000 AI 猎人追杀", 30, items);
        CnHubApi.registerMod(new CnHubApi.ModDescriptor(
                AiHuntBridge.MOD_ID,
                "1000 AI 猎人追杀",
                "高智商 HTN AI 猎手军团 · 复活玩法 · 追踪指南针",
                CnHubApi.ModCategory.GAMEPLAY,
                30,
                true,
                (enabled, server) -> {
                    if (!enabled) {
                        AiHuntBridge.engine().forceCleanupOnDisable(server);
                        CnHubApi.resetWorldCleanup(server, true);
                    }
                }
        ));
    }

    static void registerClient() {
        CnHubApi.bindClientKey(AiHuntBridge.MOD_ID, "猎人总控菜单", GLFW.GLFW_KEY_M, () -> AiHuntBridge.KEY_MENU);
        CnHubApi.bindClientKey(AiHuntBridge.MOD_ID, "复活倒地队友", GLFW.GLFW_KEY_F7, () -> AiHuntBridge.KEY_REVIVE);
        CnHubApi.bindClientKey(AiHuntBridge.MOD_ID, "冻结/解冻 AI", GLFW.GLFW_KEY_K, () -> AiHuntBridge.KEY_TOGGLE_FREEZE);
        CnHubApi.setClientMenuOpener(AiHuntBridge.MOD_ID, () -> {
            class_310 mc = class_310.method_1551();
            if (mc != null) {
                mc.method_1507(AiHuntBridge.engine().createConfigScreen(mc.field_1755));
            }
        });
    }
}
