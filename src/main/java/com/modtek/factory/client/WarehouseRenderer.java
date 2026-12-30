package com.modtek.factory.client;

import com.modtek.factory.WarehouseBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;

/** Armazem: engrenagens nas laterais e o holograma girando em cima. */
public class WarehouseRenderer implements BlockEntityRenderer<WarehouseBlockEntity> {
    @Override
    public void render(WarehouseBlockEntity be, float partial, PoseStack pose, MultiBufferSource buf, int light, int overlay) {
        var state = be.getBlockState();
        float t = be.getLevel() == null ? 0 : (be.getLevel().getGameTime() % 24000) + partial;
        Moving.part(pose, buf, state, "fab_engrenagem", light, overlay, 15.9f, 7, 8, 90, Axis.ZP, t * 1.5f, 1);
        Moving.part(pose, buf, state, "fab_engrenagem", light, overlay, .1f, 7, 8, 90, Axis.ZP, -t * 1.5f, 1);
        float bob = (float) Math.sin(t * .08) * .8f;
        Moving.part(pose, buf, state, "fab_holo", light, overlay, 11, 20.5f + bob, 3, 0, Axis.YP, t * 3, .7f);
    }
}
