package com.aihunt.shell;

import net.minecraft.class_1268;
import net.minecraft.class_1799;
import net.minecraft.class_2960;
import net.minecraft.class_4587;
import net.minecraft.class_4597;
import net.minecraft.class_5602;
import net.minecraft.class_5617;
import net.minecraft.class_572;
import net.minecraft.class_591;
import net.minecraft.class_927;
import net.minecraft.class_970;
import net.minecraft.class_989;

public class HunterEntityRenderer extends class_927<HunterEntity, class_591<HunterEntity>> {
    private final class_591<HunterEntity> wideModel;
    private final class_591<HunterEntity> slimModel;

    public HunterEntityRenderer(class_5617.class_5618 ctx) {
        super(ctx, new class_591<>(ctx.method_32167(class_5602.field_27577), false), 0.5f);
        this.wideModel = this.field_4737;
        this.slimModel = new class_591<>(ctx.method_32167(class_5602.field_27581), true);
        this.method_4046(new class_970<>(
                this,
                new class_572<>(ctx.method_32167(class_5602.field_27579)),
                new class_572<>(ctx.method_32167(class_5602.field_27580)),
                ctx.method_48481()
        ));
        this.method_4046(new class_989<>(this, ctx.method_43338()));
    }

    @Override
    public class_2960 method_3931(HunterEntity entity) {
        return AiHuntBridge.engine().resolveHunterSkin(entity);
    }

    @Override
    public void method_4072(HunterEntity entity, float yaw, float tickDelta, class_4587 matrices, class_4597 vertexConsumers, int light) {
        boolean slim = AiHuntBridge.engine().isHunterSkinSlim(entity);
        class_591<HunterEntity> activeModel = slim ? slimModel : wideModel;
        this.field_4737 = activeModel;

        int flags = entity.getActionFlags();
        class_1799 main = entity.method_5998(class_1268.field_5808);
        class_1799 off = entity.method_5998(class_1268.field_5810);

        activeModel.field_3399 = main.method_7960()
                ? class_572.class_573.field_3409
                : ((flags & HunterEntity.FLAG_BOW_AIM) != 0 ? class_572.class_573.field_3403 : class_572.class_573.field_3410);
        activeModel.field_3395 = off.method_7960()
                ? class_572.class_573.field_3409
                : ((flags & HunterEntity.FLAG_BLOCKING) != 0 ? class_572.class_573.field_3406 : class_572.class_573.field_3410);

        super.method_4072(entity, yaw, tickDelta, matrices, vertexConsumers, light);
    }

    @Override
    protected boolean method_4071(HunterEntity entity) {
        return AiHuntBridge.engine().shouldShowHunterLabel(entity);
    }
}
