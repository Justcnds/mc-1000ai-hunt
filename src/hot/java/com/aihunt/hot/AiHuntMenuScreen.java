package com.aihunt.hot;

import com.aihunt.shell.AiHuntHubCompat;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.class_2540;
import net.minecraft.class_2561;
import net.minecraft.class_2960;
import net.minecraft.class_310;
import net.minecraft.class_332;
import net.minecraft.class_4185;
import net.minecraft.class_437;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

import java.nio.file.Files;
import java.nio.file.Path;

public final class AiHuntMenuScreen extends class_437 {
    private static final int[] AI_COUNT_PRESETS = {10, 50, 100, 250, 500, 1000};
    private static final int[] ACTIVE_CAP_PRESETS = {25, 50, 100, 200, 400, 1000};
    private static final int[] REVIVE_KILL_PRESETS = {3, 5, 10, 15, 25};

    private final HotEngineImpl engine;
    private String uploadStatusMsg = "";

    private class_4185 btnAiCount;
    private class_4185 btnActiveCap;
    private class_4185 btnSpawnNow;
    private class_4185 btnFreeze;
    private class_4185 btnSkinMode;
    private class_4185 btnFriendlyFire;
    private class_4185 btnNametags;
    private class_4185 btnReviveSkill;
    private class_4185 btnHideUi;
    private class_4185 btnSlim;
    private class_4185 btnTargetCreative;

    public AiHuntMenuScreen(HotEngineImpl engine) {
        super(class_2561.method_43470("1000 AI 追杀总控面板"));
        this.engine = engine;
    }

    @Override
    protected void method_25426() {
        super.method_25426();
        int cx = this.field_22789 / 2;
        int cy = this.field_22790 / 2;
        int colW = 165;
        int h = 20;
        int gap = 24;
        int leftX = cx - colW - 8;
        int rightX = cx + 8;
        int topY = Math.max(38, cy - 92);

        // Left Column: Spawning & Match Flow
        btnAiCount = this.method_37063(btn(leftX, topY, colW, h, "", b -> {
            AiHuntConfig cfg = engine.getClientConfig();
            cfg.targetAiCount = nextInCycle(cfg.targetAiCount, AI_COUNT_PRESETS);
            engine.sendConfigUpdate(cfg);
            updateButtonLabels();
        }));

        btnActiveCap = this.method_37063(btn(leftX, topY + gap, colW, h, "", b -> {
            AiHuntConfig cfg = engine.getClientConfig();
            cfg.maxActiveEntities = nextInCycle(cfg.maxActiveEntities, ACTIVE_CAP_PRESETS);
            engine.sendConfigUpdate(cfg);
            updateButtonLabels();
        }));

        this.method_37063(btn(leftX, topY + gap * 2, 80, h,
                "刷怪魔杖", b -> {
                    engine.sendSimpleAction("give_wand");
                    uploadStatusMsg = "§a已领取刷怪魔杖！";
                }));

        this.method_37063(btn(leftX + 84, topY + gap * 2, 81, h,
                "追踪指南针", b -> {
                    engine.sendSimpleAction("give_compass");
                    uploadStatusMsg = "§a已领取猎手追踪指南针！";
                }));

        btnSpawnNow = this.method_37063(btn(leftX, topY + gap * 3, colW, h, "", b -> {
            engine.sendSimpleAction("spawn_now");
            uploadStatusMsg = "§e正在部署 AI 大军...";
        }));

        btnFreeze = this.method_37063(btn(leftX, topY + gap * 4, colW, h, "", b -> {
            AiHuntConfig cfg = engine.getClientConfig();
            cfg.freezeAi = !cfg.freezeAi;
            engine.sendConfigUpdate(cfg);
            updateButtonLabels();
        }));

        this.method_37063(btn(leftX, topY + gap * 5, colW, h,
                "§c退出挑战 (清空AI并恢复)", b -> {
                    engine.sendSimpleAction("quit_challenge");
                    uploadStatusMsg = "§7已退出挑战并清空 AI。";
                }));

        // Right Column: Skins, Rules, Revive & Director
        btnSkinMode = this.method_37063(btn(rightX, topY, colW, h, "", b -> {
            AiHuntConfig cfg = engine.getClientConfig();
            cfg.skinMode = cfg.skinMode == AiHuntConfig.SkinMode.RANDOM
                    ? AiHuntConfig.SkinMode.UNIFIED : AiHuntConfig.SkinMode.RANDOM;
            engine.sendConfigUpdate(cfg);
            updateButtonLabels();
        }));

        this.method_37063(btn(rightX, topY + gap, colW, h,
                "上传统一皮肤 (.png)", b -> openUnifiedSkinFilePicker()));

        btnFriendlyFire = this.method_37063(btn(rightX, topY + gap * 2, colW, h, "", b -> {
            AiHuntConfig cfg = engine.getClientConfig();
            cfg.friendlyFire = !cfg.friendlyFire;
            engine.sendConfigUpdate(cfg);
            updateButtonLabels();
        }));

        btnNametags = this.method_37063(btn(rightX, topY + gap * 3, colW, h, "", b -> {
            AiHuntConfig cfg = engine.getClientConfig();
            cfg.showNearNametags = !cfg.showNearNametags;
            engine.sendConfigUpdate(cfg);
            updateButtonLabels();
        }));

        btnReviveSkill = this.method_37063(btn(rightX, topY + gap * 4, colW, h, "", b -> {
            AiHuntConfig cfg = engine.getClientConfig();
            cfg.reviveKillsRequired = nextInCycle(cfg.reviveKillsRequired, REVIVE_KILL_PRESETS);
            if (cfg.reviveKillsRequired == REVIVE_KILL_PRESETS[0]) {
                cfg.aiSkillLevel = (cfg.aiSkillLevel % 3) + 1;
            }
            engine.sendConfigUpdate(cfg);
            updateButtonLabels();
        }));

        btnHideUi = this.method_37063(btn(rightX, topY + gap * 5, colW, h, "", b -> {
            AiHuntConfig cfg = engine.getClientConfig();
            cfg.hideAllUi = !cfg.hideAllUi;
            engine.sendConfigUpdate(cfg);
            updateButtonLabels();
        }));

        // Bottom row: Revive + Slim + TargetCreative + Close
        int bottomY = topY + gap * 6 + 6;
        this.method_37063(btn(leftX, bottomY, 82, h,
                "复活队友[F7]", b -> engine.sendSimpleAction("revive_now")));

        btnSlim = this.method_37063(btn(leftX + 86, bottomY, 84, h, "", b -> {
            AiHuntConfig cfg = engine.getClientConfig();
            cfg.unifiedSlimModel = !cfg.unifiedSlimModel;
            engine.sendConfigUpdate(cfg);
            updateButtonLabels();
        }));

        btnTargetCreative = this.method_37063(btn(leftX + 174, bottomY, 86, h, "", b -> {
            AiHuntConfig cfg = engine.getClientConfig();
            cfg.targetCreativePlayers = !cfg.targetCreativePlayers;
            engine.sendConfigUpdate(cfg);
            updateButtonLabels();
        }));

        this.method_37063(btn(leftX + 264, bottomY, 74, h,
                "关闭[ESC]", b -> this.method_25419()));

        boolean hubOn = AiHuntHubCompat.isEnabled("mc_1000ai_hunt");
        this.method_37063(btn(leftX, bottomY + gap, 338, h,
                "模组总开关: " + (hubOn ? "§a● 已开启 (点击关闭并清空)" : "§c○ 已关闭 (点击开启)"),
                b -> {
                    boolean next = !AiHuntHubCompat.isEnabled("mc_1000ai_hunt");
                    class_310 mc = class_310.method_1551();
                    if (mc != null && mc.method_1562() != null) {
                        if (AiHuntHubCompat.isHubLoaded()) {
                            class_2540 buf = PacketByteBufs.create();
                            buf.method_10814("toggle");
                            buf.method_10814("mc_1000ai_hunt");
                            buf.writeBoolean(next);
                            class_2960 ch = new class_2960("cnhub", "c2s_action");
                            if (ClientPlayNetworking.canSend(ch)) ClientPlayNetworking.send(ch, buf);
                        }
                        AiHuntHubCompat.setEnabled("mc_1000ai_hunt", next, mc.method_1576(), true);
                    } else {
                        AiHuntHubCompat.setEnabled("mc_1000ai_hunt", next, null, true);
                    }
                    b.method_25355(txt("模组总开关: " + (next ? "§a● 已开启 (点击关闭并清空)" : "§c○ 已关闭 (点击开启)")));
                }));

        updateButtonLabels();
    }

    public void updateButtonLabels() {
        AiHuntConfig cfg = engine.getClientConfig();
        if (btnAiCount != null) btnAiCount.method_25355(txt("AI 总数: " + cfg.targetAiCount + " 名"));
        if (btnActiveCap != null) btnActiveCap.method_25355(txt("同屏实体上限: " + cfg.maxActiveEntities));
        if (btnSpawnNow != null) btnSpawnNow.method_25355(txt("立刻生成 AI 大军 (" + engine.clientSpawnPointsCount + " 预设点)"));
        if (btnFreeze != null) btnFreeze.method_25355(txt(cfg.freezeAi ? "▶ 开始追杀行动 [K]" : "⏸ 冻结所有 AI [K]"));

        String skinModeStr = cfg.skinMode == AiHuntConfig.SkinMode.UNIFIED ? "统一皮肤" : "随机皮肤(原版+自选)";
        if (btnSkinMode != null) btnSkinMode.method_25355(txt("皮肤模式: " + skinModeStr));
        if (btnFriendlyFire != null) btnFriendlyFire.method_25355(txt("AI 互伤: " + (cfg.friendlyFire ? "§a开启" : "§c关闭")));
        if (btnNametags != null) btnNametags.method_25355(txt("近距名牌 (24格内): " + (cfg.showNearNametags ? "§a显示" : "§c隐藏")));
        if (btnReviveSkill != null) btnReviveSkill.method_25355(txt("复活需击杀: " + cfg.reviveKillsRequired + " | AI等级: " + skillLabel(cfg.aiSkillLevel)));
        if (btnHideUi != null) btnHideUi.method_25355(txt("隐藏全部 UI (拍片): " + (cfg.hideAllUi ? "§e已隐藏" : "正常")));
        if (btnSlim != null) btnSlim.method_25355(txt("模型:" + (cfg.unifiedSlimModel ? "细臂" : "宽臂")));
        if (btnTargetCreative != null) btnTargetCreative.method_25355(txt("追创造:" + (cfg.targetCreativePlayers ? "§a开" : "§7关")));
    }

    private void openUnifiedSkinFilePicker() {
        uploadStatusMsg = "正在打开皮肤文件选择器...";
        Thread t = new Thread(() -> {
            String selected = null;
            try (MemoryStack stack = MemoryStack.stackPush()) {
                PointerBuffer filters = stack.mallocPointer(1);
                filters.put(stack.UTF8("*.png"));
                filters.flip();
                selected = TinyFileDialogs.tinyfd_openFileDialog(
                        "选择统一猎手皮肤 PNG (64x64 / 64x32)",
                        null,
                        filters,
                        "Minecraft Skin PNG (*.png)",
                        false
                );
            } catch (Throwable ex) {
                ex.printStackTrace();
            }

            final String chosenFile = selected;
            if (chosenFile == null || chosenFile.isBlank()) {
                uploadStatusMsg = "已取消选择皮肤。";
                return;
            }
            try {
                byte[] bytes = Files.readAllBytes(Path.of(chosenFile));
                if (!SkinManager.isValidSkinPng(bytes)) {
                    uploadStatusMsg = "§c皮肤格式无效！请选择 64x64 或 64x32 的 PNG 文件。";
                    return;
                }
                AiHuntConfig cfg = engine.getClientConfig();
                cfg.skinMode = AiHuntConfig.SkinMode.UNIFIED;
                SkinManager.applyUnifiedSkinBytes(bytes, cfg.unifiedSlimModel);
                class_310.method_1551().execute(() -> {
                    engine.sendUnifiedSkinUpload(bytes, cfg.unifiedSlimModel);
                    engine.sendConfigUpdate(cfg);
                    uploadStatusMsg = "§a已上传统一皮肤并同步：" + Path.of(chosenFile).getFileName();
                    updateButtonLabels();
                });
            } catch (Throwable ex) {
                uploadStatusMsg = "§c读取皮肤失败: " + ex.getMessage();
            }
        }, "1000AI-SkinPicker");
        t.setDaemon(true);
        t.start();
    }

    @Override
    public void method_25394(class_332 ctx, int mouseX, int mouseY, float delta) {
        this.method_25420(ctx, mouseX, mouseY, delta);
        int cx = this.field_22789 / 2;
        int cy = this.field_22790 / 2;
        int panelW = 368;
        int panelH = 248;
        int x1 = cx - panelW / 2;
        int y1 = Math.max(12, cy - 118);

        ctx.method_25294(x1, y1, x1 + panelW, y1 + panelH, 0xCC12141B);
        ctx.method_49601(x1, y1, panelW, panelH, 0xFFE03E52);

        ctx.method_25300(this.field_22793, "§l1000 AI 追杀玩家 - 导演总控中心", cx, y1 + 8, 0xFFFFFF);
        String summary = String.format("状态: %s | 存活AI: %d/%d (实体%d) | 倒地队友: %d | 充能: %d",
                engine.clientMatchState, engine.clientAliveAi, engine.clientTotalAi,
                engine.clientActiveEntities, engine.clientDownedCount, engine.clientReviveCharges);
        ctx.method_25300(this.field_22793, summary, cx, y1 + 20, 0xB8C7E0);

        super.method_25394(ctx, mouseX, mouseY, delta);

        if (!uploadStatusMsg.isEmpty()) {
            ctx.method_25300(this.field_22793, uploadStatusMsg, cx, y1 + panelH + 6, 0x7DF9FF);
        } else {
            ctx.method_25300(this.field_22793, "提示: 刷怪魔杖右键添加出生点，Shift+右键撤销；无预设点则在玩家周围环形刷出",
                    cx, y1 + panelH + 6, 0x8F9BB3);
        }
    }

    private static class_2561 txt(String s) {
        return class_2561.method_43470(s);
    }

    private class_4185 btn(int x, int y, int w, int h, String label, class_4185.class_4241 onPress) {
        return class_4185.method_46430(txt(label), onPress)
                .method_46434(x, y, w, h)
                .method_46431();
    }

    private static int nextInCycle(int current, int[] presets) {
        for (int i = 0; i < presets.length; i++) {
            if (presets[i] == current) {
                return presets[(i + 1) % presets.length];
            }
        }
        return presets[0];
    }

    private static String skillLabel(int lvl) {
        return switch (lvl) {
            case 1 -> "普通";
            case 2 -> "聪明";
            default -> "极智追杀";
        };
    }
}
