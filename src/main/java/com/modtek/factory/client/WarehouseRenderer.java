package com.modtek.factory.client;

import com.modtek.factory.WarehouseBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;

/** Armazem: rodas dentadas nas laterais e o holograma girando em cima. */
public class WarehouseRenderer implements BlockEntityRenderer<WarehouseBlockEntity> {
    @Override
    public void render(WarehouseBlockEntity be, float partial, PoseStack pose, MultiBufferSource buf, int light, int overlay) {
        var state = be.getBlockState();
        float t = be.getLevel() == null ? 0 : (be.getLevel().getGameTime() % 24000) + partial;
        Moving.part(pose, buf, state, "warehouse_roda", light, overlay, Axis.XP, t * 1.5f, 8, 7, 8);
        pose.pushPose();
        pose.translate(0, Math.sin(t * .08) / 20, 0);
        Moving.part(pose, buf, state, "warehouse_holo", LightTexture.FULL_BRIGHT, overlay, Axis.YP, t * 3, 12, 19, 4);
        pose.popPose();
        for (int i = 0; i < be.top().size(); i++)                                              // o que mais tem, no visor
            Moving.item(pose, buf, be.getLevel(), be.top().get(i), 10 - i * 2, 7.75, -1.6, .22f, 0, LightTexture.FULL_BRIGHT, overlay);
    }
}
