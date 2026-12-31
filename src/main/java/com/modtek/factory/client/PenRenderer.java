package com.modtek.factory.client;

import com.modtek.core.client.Fx;
import com.modtek.factory.PenBlock;
import com.modtek.factory.PenBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Curral: o aspersor de racao gira. Moedor: dois rolos de laminas, um contra o outro. Sem energia, param. */
public class PenRenderer implements BlockEntityRenderer<PenBlockEntity> {
    @Override
    public void render(PenBlockEntity be, float partial, PoseStack pose, MultiBufferSource buf, int light, int overlay) {
        var state = be.getBlockState();
        float t = be.powered() && be.getLevel() != null ? (be.getLevel().getGameTime() % 24000) + partial : 0;
        pose.pushPose();
        Fx.face(pose, state.getValue(BlockStateProperties.HORIZONTAL_FACING));
        boolean grinder = state.getBlock() instanceof PenBlock g && g.grinder;
        float glow = be.powered() ? .8f + .2f * net.minecraft.util.Mth.sin(t * .09f) : 1;           // vermelha = sem energia
        Fx.shine(pose, buf, state, grinder ? "mob_grinder_luz" : "animal_pen_luz", be.powered(), overlay, glow);
        if (state.getBlock() instanceof PenBlock p && p.grinder) {
            Moving.part(pose, buf, state, "mob_grinder_rolo_a", light, overlay, Axis.XP, t * 14, 8, 10.5f, 5);
            Moving.part(pose, buf, state, "mob_grinder_rolo_b", light, overlay, Axis.XP, -t * 14, 8, 10.5f, 11);
        } else {
            Moving.part(pose, buf, state, "animal_pen_aspersor", light, overlay, Axis.YP, t * 4, 12, 13.5f, 11);
            Moving.part(pose, buf, state, be.powered() ? "animal_pen_aspersor_on" : "animal_pen_aspersor_erro", Fx.FULL, overlay, Axis.YP, t * 4, 12, 13.5f, 11);
        }
        if (state.getBlock() instanceof PenBlock p && p.grinder)                           // o que caiu gira entre os rolos
            Moving.item(pose, buf, be.getLevel(), be.shown(), 8, 14.5, 8, .5f, t * 6, light, overlay);
        else Moving.item(pose, buf, be.getLevel(), be.shown(), 10, 6, 2.5, .4f, 0, light, overlay);
        pose.popPose();
    }
}
