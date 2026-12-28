package com.modtek.core.client;

import com.modtek.core.logistics.ConveyorBlock;
import com.modtek.core.logistics.ConveyorBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** Itens andando na lona: blocos em pe, o resto deitado; pilhas grandes viram um montinho de ate 3. */
@OnlyIn(Dist.CLIENT)
public final class ConveyorRenderer implements BlockEntityRenderer<ConveyorBlockEntity> {
    @Override
    public void render(ConveyorBlockEntity be, float pt, PoseStack ps, MultiBufferSource buf, int light, int overlay) {
        if (be.loads().isEmpty()) return;
        var items = Minecraft.getInstance().getItemRenderer();
        ps.pushPose();
        Fx.face(ps, be.getBlockState().getValue(ConveyorBlock.FACING));                   // agora a lona anda para z menor
        for (ConveyorBlockEntity.Load a : be.loads()) {
            ItemStack s = a.stack;
            var model = items.getModel(s, be.getLevel(), null, 0);
            int n = s.getCount() >= 32 ? 3 : s.getCount() >= 8 ? 2 : 1;
            for (int k = 0; k < n; k++) {
                ps.pushPose();
                float x = .5f + Mth.lerp(pt, a.prevSide, a.side) + (k == 1 ? .07f : k == 2 ? -.06f : 0);
                ps.translate(x, ConveyorBlock.TOP, 1 - Mth.lerp(pt, a.prev, a.pos));
                if (model.isGui3d()) {
                    ps.translate(0, .125f + k * .2f, 0);
                    ps.mulPose(Axis.YP.rotationDegrees(k * 25));
                    ps.scale(.5f, .5f, .5f);
                } else {
                    ps.translate(0, .02f + k * .032f, 0);
                    ps.mulPose(Axis.YP.rotationDegrees(k * 25));
                    ps.mulPose(Axis.XP.rotationDegrees(90));
                    ps.scale(.45f, .45f, .45f);
                }
                items.renderStatic(s, ItemDisplayContext.FIXED, light, overlay, ps, buf, be.getLevel(), 0);
                ps.popPose();
            }
        }
        ps.popPose();
    }
}
