package com.modtek.colony.client;

import com.modtek.colony.AntNestBlockEntity;
import com.modtek.core.client.Fx;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.util.Mth;

/** A rainha no alto do Formigueiro, olhando quem chega, e os ovos na frente dela. */
public class AntNestRenderer implements BlockEntityRenderer<AntNestBlockEntity> {
    private static final float FLOOR = 9 / 16f;

    @Override
    public void render(AntNestBlockEntity be, float pt, PoseStack ps, MultiBufferSource buf, int light, int overlay) {
        if (be.getLevel() == null) return;
        var st = be.getBlockState();
        float time = be.getLevel().getGameTime() + pt, yaw = 0;
        var me = Minecraft.getInstance().player;
        var at = be.getBlockPos();
        if (me != null && me.distanceToSqr(at.getX() + .5, at.getY(), at.getZ() + .5) < 64)
            yaw = (float) Math.toDegrees(Math.atan2(-(me.getX() - at.getX() - .5), -(me.getZ() - at.getZ() - .5)));
        boolean laying = be.eggs() > 0;
        ps.pushPose();
        ps.translate(.5, FLOOR, .5);
        ps.mulPose(Axis.YP.rotationDegrees(yaw));
        float breathe = 1 + Mth.sin(time * (laying ? .3f : .08f)) * (laying ? .05f : .02f);           // o abdomen pulsa, mais forte pondo ovo
        ps.scale(1, breathe, 1);
        ps.translate(-.5, 0, -.5);
        Fx.part(ps, buf, st, "ant_queen", light, overlay, 0xFFFFFF, 1f, RenderType.cutout());
        for (int side = 0; side < 2; side++) {
            ps.pushPose();
            ps.translate((side == 0 ? 6.5 : 9.5) / 16f, 9 / 16f, 1.5 / 16f);
            ps.mulPose(Axis.ZP.rotationDegrees((side == 0 ? 1 : -1) * (26 + Mth.sin(time * .1f + side * 2) * 10)));
            ps.translate(-.5, -9 / 16f, -.5);
            Fx.part(ps, buf, st, "ant_antenna", light, overlay);
            ps.popPose();
        }
        ps.popPose();
        for (int i = 0; i < Math.min(6, be.eggs()); i++) {
            ps.pushPose();
            double a = Math.PI * 2 * i / 6 + Math.PI / 6;
            ps.translate(.5 + Math.cos(a) * .36, FLOOR, .5 + Math.sin(a) * .36);
            int left = be.eggTime(i);
            ps.mulPose(Axis.ZP.rotationDegrees(left < 80 ? Mth.sin(time * 1.3f + i) * 9 : 0));       // treme perto de chocar
            ps.translate(-.5, 0, -.5);
            Fx.part(ps, buf, st, "ant_egg", LightTexture.FULL_BRIGHT, overlay, 0xFFFFFF, .85f + .15f * Mth.sin(time * .15f + i), RenderType.cutout());
            ps.popPose();
        }
    }
}
