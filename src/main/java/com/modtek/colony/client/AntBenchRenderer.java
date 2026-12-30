package com.modtek.colony.client;

import com.modtek.colony.AntBenchBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** A peca em montagem deitada na mesa, e as de encaixe no canto. */
public class AntBenchRenderer implements BlockEntityRenderer<AntBenchBlockEntity> {
    @Override
    public void render(AntBenchBlockEntity be, float pt, PoseStack ps, MultiBufferSource buf, int light, int overlay) {
        lay(be, be.shown(), .5f, .5f, .55f, ps, buf, light, overlay);
        lay(be, be.shownPart(), .2f, .2f, .28f, ps, buf, light, overlay);
    }

    private void lay(AntBenchBlockEntity be, ItemStack s, float x, float z, float size, PoseStack ps, MultiBufferSource buf, int light, int overlay) {
        if (s.isEmpty()) return;
        ps.pushPose();
        ps.translate(x, 12.4f / 16f, z);
        ps.mulPose(Axis.XP.rotationDegrees(90));
        ps.scale(size, size, size);
        Minecraft.getInstance().getItemRenderer().renderStatic(s, ItemDisplayContext.FIXED, light, overlay, ps, buf, be.getLevel(), 0);
        ps.popPose();
    }
}
