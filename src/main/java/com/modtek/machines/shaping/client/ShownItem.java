package com.modtek.machines.shaping.client;

import com.modtek.machines.shaping.ShapingMachineBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** Materia-prima (ou a peca pronta) deitada na mesa do Torno, do Corte a Arco e do Martelo. Coordenadas em 1/16. */
@OnlyIn(Dist.CLIENT)
public final class ShownItem {
    private ShownItem() {}

    /** Na bigorna: o metal entra frio, fica em brasa, achata a cada batida e so no fim vira a peca. */
    public static void forged(ShapingMachineBlockEntity be, PoseStack pose, MultiBufferSource buffers, float y, float pt, int light, int overlay) {
        boolean work = be.hasInput() && be.speed() > .3f;
        ItemStack s = be.shown();
        if (s.isEmpty()) return;
        float k = work ? be.shownProgress(pt) : 0f, hot = work ? Math.min(1f, k * 2.5f) : 0f;
        boolean metal = s.is(net.minecraftforge.common.Tags.Items.INGOTS);
        pose.pushPose();
        pose.translate(.5f, y / 16f, .5f);
        pose.mulPose(Axis.XP.rotationDegrees(90));
        float wide = .4f * (metal ? 1f + .45f * k : 1f);
        pose.scale(wide, wide, .4f * (metal ? 1f - .6f * k : 1f));
        Minecraft.getInstance().getItemRenderer().renderStatic(s, ItemDisplayContext.FIXED, hot > .3f && metal ? 0xF000F0 : light, overlay, pose, buffers, be.getLevel(), 0);
        pose.popPose();
        if (metal && hot > 0) com.modtek.core.client.Fx.glow(pose, buffers, .5f, y / 16f + .04f, .5f, .2f + .16f * hot, com.modtek.core.client.Fx.mix(0xE03008, 0xFFB040, hot), .75f * hot);
    }

    public static void draw(ShapingMachineBlockEntity be, PoseStack pose, MultiBufferSource buffers, float x, float y, float z, float size, int light, int overlay) {
        ItemStack s = be.shown();
        if (s.isEmpty()) return;
        pose.pushPose();
        pose.translate(x / 16f, y / 16f, z / 16f);
        pose.mulPose(Axis.XP.rotationDegrees(90));
        pose.scale(size, size, size);
        Minecraft.getInstance().getItemRenderer().renderStatic(s, ItemDisplayContext.FIXED, light, overlay, pose, buffers, be.getLevel(), 0);
        pose.popPose();
    }
}
