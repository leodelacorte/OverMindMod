package com.modtek.factory.client;

import com.modtek.factory.ShelfBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;

/** A estante mostra o que guarda: ate quatro itens em cada vao. */
public class ShelfRenderer implements BlockEntityRenderer<ShelfBlockEntity> {
    @Override
    public void render(ShelfBlockEntity be, float partial, PoseStack pose, MultiBufferSource buf, int light, int overlay) {
        var list = be.shown();
        for (int i = 0; i < list.size(); i++) {
            double x = i % 2 == 0 ? 4.5 : 11.5, z = i % 4 < 2 ? 4.5 : 11.5, y = i < 4 ? 12 : 4.5;
            Moving.item(pose, buf, be.getLevel(), list.get(i), x, y, z, .42f, 0, light, overlay);
        }
    }

    @Override
    public int getViewDistance() { return 32; }
}
