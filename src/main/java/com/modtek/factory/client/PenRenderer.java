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
        if (state.getBlock() instanceof PenBlock p && p.grinder) {
            Moving.part(pose, buf, state, "mob_grinder_rolo_a", light, overlay, Axis.XP, t * 14, 8, 10.5f, 5);
            Moving.part(pose, buf, state, "mob_grinder_rolo_b", light, overlay, Axis.XP, -t * 14, 8, 10.5f, 11);
        } else Moving.part(pose, buf, state, "animal_pen_aspersor", light, overlay, Axis.YP, t * 4, 4, 13.5f, 11);
        pose.popPose();
    }
}
