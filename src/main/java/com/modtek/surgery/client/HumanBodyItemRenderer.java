package com.modtek.surgery.client;

import com.modtek.robotics.client.BodyDraw;
import com.modtek.surgery.HumanBodyItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** O corpo carregado: na mao, deitado; no inventario, de pe. */
@OnlyIn(Dist.CLIENT)
public final class HumanBodyItemRenderer extends BlockEntityWithoutLevelRenderer {
    private static HumanBodyItemRenderer one;

    private HumanBodyItemRenderer() { super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels()); }

    public static HumanBodyItemRenderer get() { return one == null ? one = new HumanBodyItemRenderer() : one; }

    @Override
    public void renderByItem(ItemStack s, ItemDisplayContext where, PoseStack ps, MultiBufferSource buf, int light, int ov) {
        ps.pushPose();
        ps.translate(.5, .5, .5);
        if (where == ItemDisplayContext.GUI || where == ItemDisplayContext.FIXED) {
            ps.mulPose(Axis.XP.rotationDegrees(14));
            ps.mulPose(Axis.YP.rotationDegrees(205));
            ps.scale(.47f, .47f, .47f);
            ps.translate(0, -1, 0);
        } else BodyDraw.layDown(ps, where.firstPerson() ? .7f : .9f);
        BodyDraw.owner(ps, buf, HumanBodyItem.owner(s), BodyDraw.Pose.LYING, light);
        ps.popPose();
    }
}
