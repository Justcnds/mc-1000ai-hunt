package com.aihunt.hot;

import net.minecraft.class_310;
import net.minecraft.class_332;

public final class AiHuntHud {
    public static void render(class_332 ctx, float tickDelta, HotEngineImpl engine) {
        AiHuntConfig cfg = engine.getClientConfig();
        if (cfg.hideAllUi) return;

        class_310 mc = class_310.method_1551();
        if (mc == null || mc.field_1772 == null || mc.field_1724 == null) return;
        if (engine.clientTotalAi <= 0 && engine.clientSpawnPointsCount == 0
                && "IDLE".equals(engine.clientMatchState)) {
            return;
        }

        int sw = ctx.method_51421();
        int sh = ctx.method_51443();
        int boxW = 176;
        int extraHint = ("RUNNING".equals(engine.clientMatchState) && !engine.clientHasTarget) ? 14 : 0;
        int boxH = (engine.clientDownedCount > 0 ? 64 : 50) + extraHint;
        int x = sw - boxW - 8;
        int y = 8;

        ctx.method_25294(x, y, x + boxW, y + boxH, 0x99101219);
        ctx.method_49601(x, y, boxW, boxH, 0xFFD93848);

        String title = switch (engine.clientMatchState) {
            case "RUNNING" -> "§c§lAI 猎手追杀中";
            case "FROZEN" -> "§e§lAI 猎手已冻结";
            case "VICTORY_DRAGON" -> "§a§l胜利：已屠龙!";
            case "VICTORY_ELIMINATED" -> "§a§l胜利：已清光 AI!";
            case "DEFEAT" -> "§4§l挑战失败";
            default -> "§b§lAI 猎手准备中";
        };

        ctx.method_25303(mc.field_1772, title, x + 6, y + 6, 0xFFFFFF);
        ctx.method_25303(mc.field_1772,
                String.format("存活 AI: §e%d§f/%d (同屏%d)", engine.clientAliveAi, engine.clientTotalAi, engine.clientActiveEntities),
                x + 6, y + 19, 0xE2E8F0);
        String skinTxt = cfg.skinMode == AiHuntConfig.SkinMode.UNIFIED ? "统一皮肤" : "随机皮肤";
        ctx.method_25303(mc.field_1772,
                "[M]菜单 [K]启停 | " + skinTxt,
                x + 6, y + 32, 0x94A3B8);

        int lineY = 46;
        if (engine.clientDownedCount > 0) {
            ctx.method_25303(mc.field_1772,
                    String.format("§b倒地:%d 充能:%d §7[F7]复活 (击杀%d/%d)",
                            engine.clientDownedCount, engine.clientReviveCharges,
                            engine.clientKillProgress, cfg.reviveKillsRequired),
                    x + 6, y + lineY, 0x7DF9FF);
            lineY += 14;
        }
        if (extraHint > 0) {
            ctx.method_25303(mc.field_1772,
                    "§e当前无生存玩家(可切生存或开追创造)",
                    x + 6, y + lineY, 0xFACC15);
        }

        // Victory / Defeat Center Banner
        if (engine.clientMatchState.startsWith("VICTORY")) {
            ctx.method_25300(mc.field_1772, "§a§l恭喜通关！人类获胜！", sw / 2, sh / 4, 0x55FF55);
        } else if ("DEFEAT".equals(engine.clientMatchState)) {
            ctx.method_25300(mc.field_1772, "§c§l全员阵亡 - AI 大军获胜", sw / 2, sh / 4, 0xFF5555);
        }
    }
}
