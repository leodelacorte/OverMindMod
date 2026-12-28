package com.modtek.robotics.client;

import com.modtek.ModTek;
import com.modtek.robotics.AiAndroidEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * Renderizador articulado do Androide Robotico:
 * - Chassi bipede em aco escuro/ceramica com articulacoes animadas ao andar.
 * - Visor e nucleo peitoral brilhantes pintados com as cores reais do site tek:// / chip de personalidade.
 */
@OnlyIn(Dist.CLIENT)
public class AiAndroidRenderer extends EntityRenderer<AiAndroidEntity> {
    private static final ResourceLocation TEX = ModTek.id("textures/entity/android.png");

    public AiAndroidRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.shadowRadius = 0.38f;
    }

    @Override
    public ResourceLocation getTextureLocation(AiAndroidEntity entity) {
        return TEX;
    }

    @Override
    public void render(AiAndroidEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
        float time = e.tickCount + pt;
        float limb = e.walkAnimation.speed(pt);
        float swing = Mth.sin(e.walkAnimation.position(pt) * 0.6662f) * 32f * limb;
        float breathe = Mth.sin(time * 0.08f) * 0.012f;

        int body = e.bodyColor();
        int trim = e.trimColor();
        boolean lowBat = e.energy() < e.maxEnergy() * 0.15f;
        boolean blinkRed = lowBat && ((e.tickCount / 8) % 2 == 0);
        int prim = blinkRed ? 0xFFFF3A30 : e.primaryColor();
        int acc = blinkRed ? 0xFFFF8880 : e.accentColor();
        int style = e.skinStyle();

        boolean pack = e.mode() == AiAndroidEntity.MODE_FARM || e.mode() == AiAndroidEntity.MODE_WORKER;
        float headYaw = Mth.clamp(Mth.wrapDegrees(Mth.rotLerp(pt, e.yHeadRotO, e.yHeadRot) - Mth.rotLerp(pt, e.yBodyRotO, e.yBodyRot)), -60f, 60f);
        ps.pushPose();
        ps.mulPose(Axis.YP.rotationDegrees(180f - Mth.rotLerp(pt, e.yBodyRotO, e.yBodyRot)));
        BodyDraw.robot(ps, buf, new com.modtek.surgery.PlayerBodyState.Skin(body, trim, prim, acc, style, e.skinId(), e.traits()),
                new BodyDraw.Pose(swing, 0, headYaw, Mth.lerp(pt, e.xRotO, e.getXRot()), breathe, pack, e.mode() == AiAndroidEntity.MODE_SENTINEL), com.modtek.surgery.client.RobotLook.of(e, time), light);
        ps.popPose();

        com.modtek.surgery.client.RigHud.bubble(e, ps, buf, pt);
        super.render(e, yaw, pt, ps, buf, light);
    }

    /** O nome so aparece em quem voce olha ou esta encostado: varios androides juntos cobriam a tela de letreiros. */
    @Override
    protected boolean shouldShowName(AiAndroidEntity e) {
        if (e.level().getBlockState(e.blockPosition()).getBlock() instanceof com.modtek.robotics.AndroidSkinStationBlock) return false;   // na cabine o nome cobriria o corpo
        return super.shouldShowName(e) && (entityRenderDispatcher.crosshairPickEntity == e || entityRenderDispatcher.distanceToSqr(e) < 2.5 * 2.5);
    }
}
