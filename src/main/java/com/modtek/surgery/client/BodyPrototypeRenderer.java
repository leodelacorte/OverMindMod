package com.modtek.surgery.client;

import com.modtek.core.client.Fx;
import com.modtek.robotics.client.AndroidModel;
import com.modtek.robotics.client.BodyDraw;
import com.modtek.surgery.BodyPrototypeBlock;
import com.modtek.surgery.BodyPrototypeBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** As partes ja montadas, penduradas no suporte. O metal comeca em latao de oficina e vai virando aco frio de androide. */
@OnlyIn(Dist.CLIENT)
public class BodyPrototypeRenderer implements BlockEntityRenderer<BodyPrototypeBlockEntity> {
    private static final int[] BODY = {0, 0xA87C3E, 0x8E7F68, 0x7E8894}, TRIM = {0, 0x6A4A20, 0x5A5046, 0x4A525C};
    private static final int AMBER = 0xFF9F1C, CYAN = 0x4DE8F0;

    public BodyPrototypeRenderer(BlockEntityRendererProvider.Context c) {}

    @Override
    public void render(BodyPrototypeBlockEntity be, float pt, PoseStack ps, MultiBufferSource buf, int unused, int ov) {
        int stage = be.stage();
        if (stage == 0 || be.getLevel() == null) return;
        float t = be.getLevel().getGameTime() + pt;
        int light = LevelRenderer.getLightColor(be.getLevel(), be.getBlockPos().above());
        var facing = be.getBlockState().getValue(BodyPrototypeBlock.FACING);
        int glow = stage >= BodyPrototypeBlockEntity.HEAD ? CYAN : AMBER;
        float hit = be.busy() ? Math.abs(Mth.sin(t * .16f)) : 0;                                     // trabalhando: o braco sobe e bate
        float right = be.busy() ? -78 + 46 * hit * hit : -14 + 6 * Mth.sin(t * .04f), yaw = 0, pitch = 6;
        var me = Minecraft.getInstance().player;
        if (me != null && me.distanceToSqr(be.getBlockPos().getCenter()) < 49) {                     // a cabeca acompanha quem chega perto
            double dx = me.getX() - be.getBlockPos().getX() - .5, dz = me.getZ() - be.getBlockPos().getZ() - .5;
            yaw = Mth.clamp(Mth.wrapDegrees((float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90 - facing.toYRot()), -65, 65);
            pitch = -4;
        }
        ps.pushPose();
        Fx.face(ps, facing);
        ps.translate(.5, 3.4 / 16, .5);
        BodyDraw.parts(ps, buf, new AndroidModel.Look(BODY[stage], TRIM[stage], glow, glow, 0), stage, right, 4 * Mth.sin(t * .035f + 2), yaw, pitch, light);
        ps.popPose();
    }
}
